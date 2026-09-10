package com.example.medicalrag.drug.embedding;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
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

    private static DrugEmbeddingException notFound() {
        return new DrugEmbeddingException(HttpStatus.NOT_FOUND, "DRUG_NOT_FOUND", "저장된 의약품을 찾을 수 없습니다.");
    }
}
