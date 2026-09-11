package com.example.medicalrag.drug.embedding;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import com.example.medicalrag.drug.search.DrugChunkSearchResponse;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class DrugVectorRepository {
    private final JdbcTemplate jdbc;
    public record Snapshot(String itemSeq, String itemName, String entpName, long version,
                           Map<DrugSection, String> sections) {}
    public record EmbeddedChunk(DrugChunkSplitter.Chunk chunk, String vector) {}
    public record ChunkView(long id, String itemSeq, String section, int chunkIndex, String content,
                            String embeddingInput, String model, int dimensions, long contentVersion) {}

    public Snapshot find(String itemSeq) {
        var results = jdbc.query("SELECT * FROM drug WHERE item_seq = ?", (rs, row) -> {
            var sections = new EnumMap<DrugSection, String>(DrugSection.class);
            for (var section : DrugSection.values()) sections.put(section, rs.getString(section.column));
            return new Snapshot(itemSeq, rs.getString("item_name"), rs.getString("entp_name"),
                    rs.getLong("content_version"), sections);
        }, itemSeq);
        if (results.isEmpty()) throw notFound();
        return results.getFirst();
    }

    @Transactional
    public void replace(Snapshot snapshot, String model, List<EmbeddedChunk> chunks) {
        var versions = jdbc.queryForList("SELECT content_version FROM drug WHERE item_seq = ? FOR UPDATE",
                Long.class, snapshot.itemSeq());
        if (versions.isEmpty()) throw notFound();
        if (versions.getFirst() != snapshot.version()) {
            throw new DrugEmbeddingException(HttpStatus.CONFLICT, "DRUG_CHANGED",
                    "임베딩 중 의약품 정보가 변경되었습니다. 다시 요청해 주세요.");
        }
        jdbc.update("DELETE FROM drug_chunk WHERE item_seq = ?", snapshot.itemSeq());
        for (var embedded : chunks) {
            var chunk = embedded.chunk();
            jdbc.update("""
                    INSERT INTO drug_chunk(item_seq, section, chunk_index, content, embedding_input,
                        embedding, embedding_model, content_version)
                    VALUES (?, ?, ?, ?, ?, CAST(? AS vector), ?, ?)
                    """, snapshot.itemSeq(), chunk.section().name(), chunk.index(), chunk.content(),
                    chunk.embeddingInput(), embedded.vector(), model, snapshot.version());
        }
    }

    public List<ChunkView> findChunks(String itemSeq) {
        find(itemSeq);
        return jdbc.query("""
                SELECT c.*, vector_dims(c.embedding) AS dimensions FROM drug_chunk c
                JOIN drug d ON d.item_seq = c.item_seq AND d.content_version = c.content_version
                WHERE c.item_seq = ? ORDER BY c.id
                """, (rs, row) -> new ChunkView(rs.getLong("id"), itemSeq, rs.getString("section"),
                rs.getInt("chunk_index"), rs.getString("content"), rs.getString("embedding_input"),
                rs.getString("embedding_model"), rs.getInt("dimensions"), rs.getLong("content_version")), itemSeq);
    }

    public List<String> findPendingItemSeqs(String model, int limit) {
        return jdbc.queryForList("""
                SELECT d.item_seq
                FROM drug d
                WHERE d.embedding_skipped_version IS DISTINCT FROM d.content_version
                  AND NOT EXISTS (
                    SELECT 1 FROM drug_chunk c
                    WHERE c.item_seq = d.item_seq
                      AND c.embedding_model = ?
                      AND c.content_version = d.content_version
                  )
                ORDER BY d.item_seq
                LIMIT ?
                """, String.class, model, limit);
    }

    public long countPending(String model) {
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM drug d
                WHERE d.embedding_skipped_version IS DISTINCT FROM d.content_version
                  AND NOT EXISTS (
                    SELECT 1 FROM drug_chunk c
                    WHERE c.item_seq = d.item_seq
                      AND c.embedding_model = ?
                      AND c.content_version = d.content_version
                  )
                """, Long.class, model);
        return count == null ? 0 : count;
    }

    public void markNoContent(Snapshot snapshot) {
        int updated = jdbc.update("""
                UPDATE drug SET embedding_skipped_version = content_version
                WHERE item_seq = ? AND content_version = ?
                """, snapshot.itemSeq(), snapshot.version());
        if (updated != 1) {
            throw new DrugEmbeddingException(HttpStatus.CONFLICT, "DRUG_CHANGED",
                    "임베딩 중 의약품 정보가 변경되었습니다. 다시 요청해 주세요.");
        }
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public void requireSearchReady(String itemSeq, String model) {
        find(itemSeq);
        Boolean ready = jdbc.queryForObject("""
                SELECT COUNT(*) > 0 AND COALESCE(BOOL_AND(
                    c.embedding_model IS NOT DISTINCT FROM ?
                    AND c.content_version = d.content_version), false)
                FROM drug_chunk c JOIN drug d ON d.item_seq = c.item_seq
                WHERE c.item_seq = ?
                """, Boolean.class, model, itemSeq);
        if (!Boolean.TRUE.equals(ready)) {
            throw new DrugEmbeddingException(HttpStatus.CONFLICT, "DRUG_SEARCH_NOT_READY",
                    "현재 모델로 의약품 임베딩 저장을 먼저 완료해 주세요.");
        }
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<DrugChunkSearchResponse> search(String itemSeq, String model, String vector, int topK) {
        // 질문 임베딩 도중 원문/청크가 바뀌었을 수 있으므로 같은 DB 스냅샷에서 재검사합니다.
        requireSearchReady(itemSeq, model);
        return jdbc.query("""
                SELECT c.id, c.item_seq, d.item_name, d.entp_name, c.section, c.chunk_index,
                       c.content, c.content_version, d.source_url, d.source_update_date,
                       1 - (c.embedding <=> CAST(? AS vector)) AS similarity
                FROM drug_chunk c JOIN drug d ON d.item_seq = c.item_seq
                WHERE c.item_seq = ? AND c.embedding_model = ?
                    AND c.content_version = d.content_version
                ORDER BY c.embedding <=> CAST(? AS vector), c.id
                LIMIT ?
                """, (rs, row) -> new DrugChunkSearchResponse(rs.getLong("id"), rs.getString("item_seq"),
                rs.getString("item_name"), rs.getString("entp_name"), rs.getString("section"),
                DrugSection.valueOf(rs.getString("section")).label, rs.getInt("chunk_index"),
                rs.getString("content"), rs.getDouble("similarity"), rs.getString("source_url"),
                rs.getString("source_update_date"), rs.getLong("content_version")),
                vector, itemSeq, model, vector, topK);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public void requireGlobalSearchReady(String model) {
        Boolean hasChunks = jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM drug_chunk c
                    JOIN drug d ON d.item_seq = c.item_seq
                    WHERE c.embedding_model = ?
                      AND c.content_version = d.content_version
                )
                """, Boolean.class, model);
        long remaining = countPending(model);
        if (!Boolean.TRUE.equals(hasChunks) || remaining > 0) {
            throw new DrugEmbeddingException(HttpStatus.CONFLICT, "DRUG_CORPUS_NOT_READY",
                    "전체 의약품 임베딩을 먼저 완료해 주세요. 남은 품목: " + remaining);
        }
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<DrugChunkSearchResponse> searchAll(String model, String vector, int topK) {
        // 질문 임베딩 생성 중 데이터가 갱신될 수 있으므로 검색 직전에 전체 준비 상태를 다시 확인합니다.
        requireGlobalSearchReady(model);
        return jdbc.query("""
                SELECT c.id, c.item_seq, d.item_name, d.entp_name, c.section, c.chunk_index,
                       c.content, c.content_version, d.source_url, d.source_update_date,
                       1 - (c.embedding <=> CAST(? AS vector)) AS similarity
                FROM drug_chunk c JOIN drug d ON d.item_seq = c.item_seq
                WHERE c.embedding_model = ?
                  AND c.content_version = d.content_version
                ORDER BY c.embedding <=> CAST(? AS vector), c.id
                LIMIT ?
                """, (rs, row) -> mapSearchResponse(rs), vector, model, vector, topK);
    }

    private static DrugChunkSearchResponse mapSearchResponse(java.sql.ResultSet rs)
            throws java.sql.SQLException {
        return new DrugChunkSearchResponse(rs.getLong("id"), rs.getString("item_seq"),
                rs.getString("item_name"), rs.getString("entp_name"), rs.getString("section"),
                DrugSection.valueOf(rs.getString("section")).label, rs.getInt("chunk_index"),
                rs.getString("content"), rs.getDouble("similarity"), rs.getString("source_url"),
                rs.getString("source_update_date"), rs.getLong("content_version"));
    }

    private static DrugEmbeddingException notFound() {
        return new DrugEmbeddingException(HttpStatus.NOT_FOUND, "DRUG_NOT_FOUND", "저장된 의약품을 찾을 수 없습니다.");
    }
}
