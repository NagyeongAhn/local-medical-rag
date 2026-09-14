package com.example.medicalrag.document.search;

import com.example.medicalrag.document.exception.DocumentNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

// pgvector 연산은 JDBC로 처리합니다. 문서·페이지의 기존 JPA 저장은 유지합니다.
@Repository
@RequiredArgsConstructor
public class ChunkVectorRepository {
    private final JdbcTemplate jdbc;

    public record Chunk(long id, String content) {}
    public record ChunkEmbedding(long id, String vector) {}

    private void requireDocument(UUID documentId, boolean lock) {
        var ids = jdbc.queryForList("SELECT id FROM medical_document WHERE id = ? AND owner_id = ?"
                + (lock ? " FOR UPDATE" : ""), UUID.class, documentId, com.example.medicalrag.auth.CurrentUser.id());
        if (ids.isEmpty()) throw new DocumentNotFoundException(documentId);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<Chunk> findChunks(UUID documentId) {
        requireDocument(documentId, false);
        var chunks = jdbc.query("""
                SELECT id, content FROM medical_document_chunk
                WHERE document_id = ? ORDER BY chunk_index
                """, (rs, row) -> new Chunk(rs.getLong("id"), rs.getString("content")), documentId);
        if (chunks.isEmpty()) {
            throw new DocumentSearchNotReadyException("청크가 없습니다. 문서를 다시 업로드해 주세요.");
        }
        return chunks;
    }

    // 모델 호출이 끝난 후 짧은 트랜잭션으로 전체 갱신합니다. 재요청은 기존 값을 덮어씁니다.
    @Transactional
    public void saveAll(UUID documentId, String model, List<ChunkEmbedding> embeddings) {
        requireDocument(documentId, true);
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM medical_document_chunk WHERE document_id = ?", Integer.class, documentId);
        if (embeddings.isEmpty() || count != embeddings.size()
                || embeddings.stream().map(ChunkEmbedding::id).distinct().count() != embeddings.size()) {
            throw new DocumentSearchNotReadyException("문서 청크가 변경되었습니다. 임베딩 저장을 다시 요청해 주세요.");
        }
        for (var embedding : embeddings) {
            int updated = jdbc.update("""
                    UPDATE medical_document_chunk
                    SET embedding = CAST(? AS vector), embedding_model = ?, embedded_at = CURRENT_TIMESTAMP
                    WHERE id = ? AND document_id = ?
                    """, embedding.vector(), model, embedding.id(), documentId);
            if (updated != 1) {
                throw new DocumentSearchNotReadyException("문서 청크가 변경되었습니다. 임베딩 저장을 다시 요청해 주세요.");
            }
        }
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public void requireSearchReady(UUID documentId, String model) {
        requireDocument(documentId, false);
        Boolean ready = jdbc.queryForObject("""
                SELECT COUNT(*) > 0 AND COALESCE(BOOL_AND(embedding IS NOT NULL
                    AND embedding_model IS NOT DISTINCT FROM ?), false)
                FROM medical_document_chunk WHERE document_id = ?
                """, Boolean.class, model, documentId);
        if (!Boolean.TRUE.equals(ready)) {
            throw new DocumentSearchNotReadyException("문서의 임베딩 저장을 먼저 완료해 주세요.");
        }
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<ChunkSearchResponse> search(UUID documentId, String model, String vector, int topK) {
        requireSearchReady(documentId, model);
        return jdbc.query("""
                SELECT c.id, c.document_id, d.original_filename, c.page_number, c.chunk_index, c.content,
                       1 - (c.embedding <=> CAST(? AS vector)) AS similarity
                FROM medical_document_chunk c JOIN medical_document d ON d.id = c.document_id
                WHERE c.document_id = ? AND c.embedding_model = ? AND c.embedding IS NOT NULL
                ORDER BY c.embedding <=> CAST(? AS vector), c.chunk_index
                LIMIT ?
                """, (rs, row) -> new ChunkSearchResponse(rs.getLong("id"),
                rs.getObject("document_id", UUID.class), rs.getString("original_filename"),
                rs.getInt("page_number"), rs.getInt("chunk_index"), rs.getString("content"),
                rs.getDouble("similarity")), vector, documentId, model, vector, topK);
    }
}
