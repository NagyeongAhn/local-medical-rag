package com.example.medicalrag.drug;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.*;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "MEDICAL_RAG_MFDS_LIVE_TEST", matches = "true")
class MfdsDrugLiveIntegrationTest {
    @Configuration
    @Import({MfdsClientConfig.class, MfdsDrugClient.class})
    static class Config {
        @Bean ObjectMapper mapper() { return new ObjectMapper(); }
    }

    @Test
    void loadsDotEnvAndCallsOfficialApi() {
        // 자동 설정을 사용하지 않으므로 DB나 Ollama를 시작하거나 변경하지 않습니다.
        try (var context = new SpringApplicationBuilder(Config.class).web(WebApplicationType.NONE).run()) {
            var result = context.getBean(MfdsDrugClient.class)
                    .search(new DrugSearchRequest(null, null, 1, 1));
            assertTrue(result.totalCount() > 0);
            assertEquals(1, result.items().size());
            assertNotNull(result.items().getFirst().itemSeq());
            System.out.println("MFDS_LIVE_OK: returned=" + result.items().size() + ", total=" + result.totalCount());
        }
    }
}
