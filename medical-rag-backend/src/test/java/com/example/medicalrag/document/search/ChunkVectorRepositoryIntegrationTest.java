package com.example.medicalrag.document.search;

import com.example.medicalrag.document.exception.DocumentNotFoundException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

// 지정한 로컬 DB에 임시 스키마를 만들고 테스트 종료 시 해당 스키마만 삭제합니다.
@EnabledIfEnvironmentVariable(named = "MEDICAL_RAG_TEST_DB_URL", matches = ".+")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChunkVectorRepositoryIntegrationTest {
    @Configuration
    @EnableTransactionManagement
    static class Transactions {}

    private AnnotationConfigApplicationContext context;
    private JdbcTemplate jdbc;
    private JdbcTemplate admin;
    private ChunkVectorRepository repository;
    private final String schema = "chunk_test_" + UUID.randomUUID().toString().replace("-", "");
    private UUID doc;
    private UUID owner;
    private long first;
    private long second;

    @BeforeAll
    void setup() {
        String url = System.getenv("MEDICAL_RAG_TEST_DB_URL");
        String user = System.getenv("MEDICAL_RAG_TEST_DB_USER");
        String password = System.getenv("MEDICAL_RAG_TEST_DB_PASSWORD");
        admin = new JdbcTemplate(new DriverManagerDataSource(url, user, password));
        admin.execute("CREATE SCHEMA " + schema);
        var dataSource = new DriverManagerDataSource(url + (url.contains("?") ? "&" : "?")
                + "currentSchema=" + schema + ",public", user, password);
        Flyway.configure().dataSource(dataSource).defaultSchema(schema).schemas(schema)
                .locations("classpath:db/migration").load().migrate();
        jdbc = new JdbcTemplate(dataSource);
        context = new AnnotationConfigApplicationContext();
        context.register(Transactions.class);
        context.registerBean(JdbcTemplate.class, () -> jdbc);
        context.registerBean(DataSourceTransactionManager.class, () -> new DataSourceTransactionManager(dataSource));
        context.registerBean(ChunkVectorRepository.class);
        context.refresh();
        repository = context.getBean(ChunkVectorRepository.class);
    }

    @BeforeEach
    void fixtures() {
        owner = UUID.randomUUID();
        jdbc.update("INSERT INTO app_user(id, email, password_hash) VALUES (?, ?, 'test-hash')",
                owner, owner + "@example.test");
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(owner, null, List.of()));
        doc = document();
        first = chunk(doc, 0, "검사 결과");
        second = chunk(doc, 1, "처방 정보");
    }

    private UUID document() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO medical_document(id, owner_id, original_filename, content_type, file_size, page_count) "
                + "VALUES (?, ?, 'test.pdf', 'application/pdf', 10, 1)", id, owner);
        return id;
    }

    private long chunk(UUID id, int index, String content) {
        return jdbc.queryForObject("INSERT INTO medical_document_chunk(document_id, page_number, chunk_index, content) "
                + "VALUES (?, 1, ?, ?) RETURNING id", Long.class, id, index, content);
    }

    private String vector(int axis) {
        float[] values = new float[1024]; values[axis] = 1;
        return Arrays.toString(values);
    }

    private void index() {
        repository.saveAll(doc, "bge-m3", List.of(new ChunkVectorRepository.ChunkEmbedding(first, vector(0)),
                new ChunkVectorRepository.ChunkEmbedding(second, vector(1))));
    }

    @Test
    void ranksByCosineSimilarityAndRestrictsDocumentAndLimit() {
        index();
        UUID other = document();
        long otherChunk = chunk(other, 0, "다른 문서");
        repository.saveAll(other, "bge-m3", List.of(new ChunkVectorRepository.ChunkEmbedding(otherChunk, vector(0))));
        var results = repository.search(doc, "bge-m3", vector(0), 2);
        assertEquals(List.of(first, second), results.stream().map(ChunkSearchResponse::chunkId).toList());
        assertEquals(1.0, results.get(0).similarity(), 0.00001);
        assertEquals(0.0, results.get(1).similarity(), 0.00001);
        assertEquals(1, repository.search(doc, "bge-m3", vector(0), 1).size());
    }

    @Test
    void unindexedPartialAndDifferentModelAreRejected() {
        assertThrows(DocumentSearchNotReadyException.class, () -> repository.search(doc, "bge-m3", vector(0), 5));
        index();
        assertThrows(DocumentSearchNotReadyException.class, () -> repository.search(doc, "other", vector(0), 5));
        jdbc.update("UPDATE medical_document_chunk SET embedding=NULL, embedding_model=NULL, embedded_at=NULL WHERE id=?", first);
        assertThrows(DocumentSearchNotReadyException.class, () -> repository.search(doc, "bge-m3", vector(0), 5));
    }

    @Test
    void failedSaveRollsBackEarlierUpdates() {
        assertThrows(RuntimeException.class, () -> repository.saveAll(doc, "bge-m3", List.of(
                new ChunkVectorRepository.ChunkEmbedding(first, vector(0)),
                new ChunkVectorRepository.ChunkEmbedding(second, "[1,2]"))));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM medical_document_chunk "
                + "WHERE document_id=? AND embedding IS NOT NULL", Integer.class, doc));
    }

    @Test
    void repeatedIndexingOverwritesAndDocumentDeletionCascades() {
        index(); index();
        assertEquals(2, repository.findChunks(doc).size());
        jdbc.update("DELETE FROM medical_document WHERE id=?", doc);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM medical_document_chunk WHERE document_id=?", Integer.class, doc));
        assertThrows(DocumentNotFoundException.class, () -> repository.findChunks(doc));
    }

    @AfterAll
    void cleanup() {
        if (context != null) context.close();
        if (admin != null) admin.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
    }

    @AfterEach
    void clearAuthentication() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    void anotherUserCannotReadSearchOrOverwriteDocumentEmbeddings() {
        index();
        var stranger = UUID.randomUUID();
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(stranger, null, List.of()));
        assertThrows(DocumentNotFoundException.class, () -> repository.findChunks(doc));
        assertThrows(DocumentNotFoundException.class, () -> repository.search(doc, "bge-m3", vector(0), 3));
        assertThrows(DocumentNotFoundException.class, () -> repository.saveAll(doc, "bge-m3",
                List.of(new ChunkVectorRepository.ChunkEmbedding(first, vector(1)),
                        new ChunkVectorRepository.ChunkEmbedding(second, vector(0)))));
    }
}
