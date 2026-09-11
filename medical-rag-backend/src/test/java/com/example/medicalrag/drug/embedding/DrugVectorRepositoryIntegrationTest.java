package com.example.medicalrag.drug.embedding;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "MEDICAL_RAG_TEST_DB_URL", matches = ".+")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DrugVectorRepositoryIntegrationTest {
    @Configuration @EnableTransactionManagement static class Transactions {}
    private AnnotationConfigApplicationContext context;
    private JdbcTemplate jdbc, admin;
    private DrugVectorRepository repository;
    private final String schema = "drug_test_" + UUID.randomUUID().toString().replace("-", "");
    private String id;

    @BeforeAll
    void setup() {
        String url = System.getenv("MEDICAL_RAG_TEST_DB_URL");
        String user = System.getenv("MEDICAL_RAG_TEST_DB_USER");
        String password = System.getenv("MEDICAL_RAG_TEST_DB_PASSWORD");
        admin = new JdbcTemplate(new DriverManagerDataSource(url, user, password));
        admin.execute("CREATE SCHEMA " + schema);
        var ds = new DriverManagerDataSource(url + "?currentSchema=" + schema + ",public", user, password);
        Flyway.configure().dataSource(ds).defaultSchema(schema).schemas(schema).locations("classpath:db/migration").load().migrate();
        jdbc = new JdbcTemplate(ds);
        context = new AnnotationConfigApplicationContext();
        context.register(Transactions.class);
        context.registerBean(JdbcTemplate.class, () -> jdbc);
        context.registerBean(DataSourceTransactionManager.class, () -> new DataSourceTransactionManager(ds));
        context.registerBean(DrugVectorRepository.class);
        context.refresh();
        repository = context.getBean(DrugVectorRepository.class);
    }

    @BeforeEach
    void fixture() {
        id = Long.toString(System.nanoTime());
        jdbc.update("""
                INSERT INTO drug(item_seq,item_name,efficacy,source_url,source_payload,created_at,fetched_at)
                VALUES (?, '가상제품', '가상효능', 'test', '{}', now(), now())
                """, id);
    }

    private List<DrugVectorRepository.EmbeddedChunk> chunks(String content) {
        float[] vector = new float[1024]; vector[0] = 1;
        return List.of(new DrugVectorRepository.EmbeddedChunk(
                new DrugChunkSplitter.Chunk(DrugSection.EFFICACY, 0, content, "제품명: 가상제품\n" + content), Arrays.toString(vector)));
    }

    @Test
    void replacementDoesNotDuplicateAndDeletionCascades() {
        var snapshot = repository.find(id);
        repository.replace(snapshot, "bge-m3", chunks("첫 내용"));
        repository.replace(snapshot, "bge-m3", chunks("교체 내용"));
        var stored = repository.findChunks(id);
        assertEquals(1, stored.size());
        assertEquals("교체 내용", stored.getFirst().content());
        assertEquals(1024, stored.getFirst().dimensions());
        jdbc.update("DELETE FROM drug WHERE item_seq=?", id);
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM drug_chunk WHERE item_seq=?", Integer.class, id));
    }

    @Test
    void failedReplacementKeepsPreviousVectors() {
        var snapshot = repository.find(id);
        repository.replace(snapshot, "bge-m3", chunks("기존"));
        var bad = new DrugVectorRepository.EmbeddedChunk(chunks("잘못된 벡터").getFirst().chunk(), "[1,2]");
        assertThrows(RuntimeException.class, () -> repository.replace(snapshot, "bge-m3", List.of(bad)));
        assertEquals("기존", repository.findChunks(id).getFirst().content());
    }

    @Test
    void sourceUpdateInvalidatesVectorsAndRejectsStaleEmbedding() {
        var snapshot = repository.find(id);
        repository.replace(snapshot, "bge-m3", chunks("기존"));
        jdbc.update("UPDATE drug SET efficacy='변경' WHERE item_seq=?", id);
        assertTrue(repository.findChunks(id).isEmpty());
        assertEquals(snapshot.version() + 1, repository.find(id).version());
        assertEquals("DRUG_CHANGED", assertThrows(DrugEmbeddingException.class,
                () -> repository.replace(snapshot, "bge-m3", chunks("오래된 내용"))).code);
    }

    @Test
    void timestampOnlyUpdateKeepsVectors() {
        var snapshot = repository.find(id);
        repository.replace(snapshot, "bge-m3", chunks("유지"));
        jdbc.update("UPDATE drug SET fetched_at=now() WHERE item_seq=?", id);
        assertEquals(snapshot.version(), repository.find(id).version());
        assertEquals(1, repository.findChunks(id).size());
    }

    @Test
    void searchRanksAndLimitsOnlySelectedDrug() {
        float[] near = new float[1024]; near[0] = 1;
        float[] far = new float[1024]; far[1] = 1;
        repository.replace(repository.find(id), "bge-m3", List.of(
                new DrugVectorRepository.EmbeddedChunk(new DrugChunkSplitter.Chunk(
                        DrugSection.STORAGE, 0, "보관", "보관"), Arrays.toString(near)),
                new DrugVectorRepository.EmbeddedChunk(new DrugChunkSplitter.Chunk(
                        DrugSection.EFFICACY, 0, "효능", "효능"), Arrays.toString(far))));
        String other = id + "x";
        jdbc.update("""
                INSERT INTO drug(item_seq,item_name,source_url,source_payload,created_at,fetched_at)
                VALUES (?, '다른제품', 'test', '{}', now(), now())
                """, other);
        repository.replace(repository.find(other), "bge-m3", chunks("다른제품"));
        var results = repository.search(id, "bge-m3", Arrays.toString(near), 1);
        assertEquals(1, results.size());
        assertEquals(id, results.getFirst().itemSeq());
        assertEquals("보관법", results.getFirst().sectionLabel());
        assertEquals(1.0, results.getFirst().similarity(), 0.00001);
        assertEquals(2, repository.search(id, "bge-m3", Arrays.toString(near), 20).size());
    }

    @Test
    void searchRejectsMissingUnembeddedDifferentModelAndUpdatedDrug() {
        String vector = chunks("내용").getFirst().vector();
        assertEquals("DRUG_NOT_FOUND", assertThrows(DrugEmbeddingException.class,
                () -> repository.search("missing", "bge-m3", vector, 3)).code);
        assertEquals("DRUG_SEARCH_NOT_READY", assertThrows(DrugEmbeddingException.class,
                () -> repository.search(id, "bge-m3", vector, 3)).code);
        repository.replace(repository.find(id), "other-model", chunks("내용"));
        assertThrows(DrugEmbeddingException.class, () -> repository.search(id, "bge-m3", vector, 3));
        repository.replace(repository.find(id), "bge-m3", chunks("내용"));
        jdbc.update("UPDATE drug SET efficacy='변경' WHERE item_seq=?", id);
        assertThrows(DrugEmbeddingException.class, () -> repository.search(id, "bge-m3", vector, 3));
    }

    @Test
    void batchQueueExcludesCurrentEmbeddingAndSkippedEmptyVersion() {
        assertTrue(repository.findPendingItemSeqs("bge-m3", 100).contains(id));

        var snapshot = repository.find(id);
        repository.markNoContent(snapshot);
        assertFalse(repository.findPendingItemSeqs("bge-m3", 100).contains(id));

        jdbc.update("UPDATE drug SET efficacy='변경된 효능' WHERE item_seq=?", id);
        assertTrue(repository.findPendingItemSeqs("bge-m3", 100).contains(id));

        repository.replace(repository.find(id), "bge-m3", chunks("현재 임베딩"));
        assertFalse(repository.findPendingItemSeqs("bge-m3", 100).contains(id));
        assertTrue(repository.findPendingItemSeqs("다른모델", 100).contains(id));
    }

    @Test
    void globalSearchRequiresCompleteCorpusAndSearchesAcrossProducts() {
        String other = id + "x";
        jdbc.update("""
                INSERT INTO drug(item_seq,item_name,efficacy,source_url,source_payload,created_at,fetched_at)
                VALUES (?, '다른제품', '다른효능', 'test', '{}', now(), now())
                """, other);
        repository.replace(repository.find(id), "bge-m3", chunks("첫 제품"));

        assertEquals("DRUG_CORPUS_NOT_READY", assertThrows(DrugEmbeddingException.class,
                () -> repository.requireGlobalSearchReady("bge-m3")).code);

        float[] far = new float[1024]; far[1] = 1;
        repository.replace(repository.find(other), "bge-m3", List.of(
                new DrugVectorRepository.EmbeddedChunk(new DrugChunkSplitter.Chunk(
                        DrugSection.EFFICACY, 0, "다른 제품", "다른 제품"), Arrays.toString(far))));
        repository.requireGlobalSearchReady("bge-m3");

        String near = chunks("질문과 가까움").getFirst().vector();
        var results = repository.searchAll("bge-m3", near, 2);
        assertEquals(2, results.size());
        assertEquals(id, results.getFirst().itemSeq());

        jdbc.update("UPDATE drug SET efficacy='갱신됨' WHERE item_seq=?", other);
        assertThrows(DrugEmbeddingException.class,
                () -> repository.searchAll("bge-m3", near, 2));
    }

    @AfterEach
    void clearFixtures() {
        jdbc.update("DELETE FROM drug");
    }

    @AfterAll
    void cleanup() {
        if (context != null) context.close();
        if (admin != null) admin.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
    }
}
