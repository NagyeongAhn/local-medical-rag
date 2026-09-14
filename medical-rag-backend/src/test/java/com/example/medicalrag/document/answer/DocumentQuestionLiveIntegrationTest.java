package com.example.medicalrag.document.answer;

import com.example.medicalrag.MedicalRagBackendApplication;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

// 실제 Ollama 모델과 PostgreSQL이 필요한 선택 실행 테스트입니다. 사용자 문서는 사용하지 않습니다.
@EnabledIfEnvironmentVariable(named = "MEDICAL_RAG_LIVE_TEST", matches = "true")
class DocumentQuestionLiveIntegrationTest {
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private String token;

    @Test
    void koreanPdfCanBeUploadedIndexedAndAnsweredWithRealSources() throws Exception {
        String url = System.getenv("MEDICAL_RAG_TEST_DB_URL");
        String user = System.getenv("MEDICAL_RAG_TEST_DB_USER");
        String password = System.getenv("MEDICAL_RAG_TEST_DB_PASSWORD");
        String schema = "qa_test_" + UUID.randomUUID().toString().replace("-", "");
        var admin = new JdbcTemplate(new DriverManagerDataSource(url, user, password));
        admin.execute("CREATE SCHEMA " + schema);
        try (var context = new SpringApplicationBuilder(MedicalRagBackendApplication.class).run(
                "--server.port=0",
                "--spring.datasource.url=" + url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema + ",public",
                "--spring.datasource.username=" + user,
                "--spring.datasource.password=" + password,
                "--spring.flyway.default-schema=" + schema,
                "--spring.flyway.schemas=" + schema,
                "--spring.jpa.properties.hibernate.default_schema=" + schema)) {
            String base = "http://localhost:" + context.getEnvironment().getProperty("local.server.port");
            String credentials = "{\"email\":\"live@example.test\",\"password\":\"test-password-123\"}";
            assertEquals(201, post(base + "/api/auth/register", credentials).statusCode());
            var login = post(base + "/api/auth/login", credentials);
            assertEquals(200, login.statusCode(), login.body());
            token = json.readTree(login.body()).get("accessToken").asString();
            String boundary = "fixture-" + UUID.randomUUID();
            var body = new ByteArrayOutputStream();
            body.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"fictional-guide.pdf\"\r\n"
                    + "Content-Type: application/pdf\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            body.writeBytes(pdf());
            body.writeBytes(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
            var uploaded = http.send(HttpRequest.newBuilder(URI.create(base + "/api/documents"))
                    .header("Authorization", "Bearer " + token)
                    .timeout(Duration.ofSeconds(30)).header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(201, uploaded.statusCode(), uploaded.body());
            String id = json.readTree(uploaded.body()).get("id").asString();
            assertEquals(2, json.readTree(uploaded.body()).get("pageCount").asInt());

            var indexed = post(base + "/api/documents/" + id + "/embeddings", "");
            assertEquals(200, indexed.statusCode(), indexed.body());
            assertEquals(2, json.readTree(indexed.body()).get("chunkCount").asInt());

            var answered = post(base + "/api/documents/" + id + "/questions",
                    "{\"question\":\"문서 접수 코드는 무엇인가요?\",\"topK\":2}");
            assertEquals(200, answered.statusCode(), answered.body());
            var result = json.readTree(answered.body());
            assertTrue(result.get("answer").asString().contains("BLUE-4729"), answered.body());
            assertFalse(result.get("sources").isEmpty(), answered.body());
            boolean correctSource = false;
            for (var source : result.get("sources")) {
                assertEquals(id, source.get("documentId").asString());
                assertEquals("fictional-guide.pdf", source.get("originalFilename").asString());
                assertTrue(result.get("answer").asString().contains("[" + source.get("sourceId").asString() + "]"));
                if (source.get("pageNumber").asInt() == 1 && source.get("content").asString().contains("BLUE-4729")) {
                    correctSource = true;
                }
            }
            assertTrue(correctSource, answered.body());
            System.out.println("LIVE_QA_RESULT=" + answered.body());
        } finally {
            admin.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        }
    }

    private HttpResponse<String> post(String url, String body) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(3))
                .header("Content-Type", "application/json");
        if (token != null) builder.header("Authorization", "Bearer " + token);
        return http.send(builder.POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private byte[] pdf() throws Exception {
        try (var pdf = new PDDocument(); var output = new ByteArrayOutputStream()) {
            var font = PDType0Font.load(pdf, new File(System.getenv("MEDICAL_RAG_TEST_FONT")));
            for (String text : List.of("가상 안내문: 문서 접수 코드는 BLUE-4729입니다.",
                    "가상 안내문: 자료 보관 기간은 7일입니다.")) {
                var page = new PDPage(); pdf.addPage(page);
                try (var stream = new PDPageContentStream(pdf, page)) {
                    stream.beginText(); stream.setFont(font, 12); stream.newLineAtOffset(40, 700);
                    stream.showText(text); stream.endText();
                }
            }
            pdf.save(output);
            return output.toByteArray();
        }
    }
}
