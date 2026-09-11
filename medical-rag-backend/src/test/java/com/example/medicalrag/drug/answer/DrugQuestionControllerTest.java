package com.example.medicalrag.drug.answer;

import com.example.medicalrag.common.error.GlobalExceptionHandler;
import com.example.medicalrag.document.answer.*;
import com.example.medicalrag.drug.embedding.DrugEmbeddingException;
import org.junit.jupiter.api.Test;
import org.springframework.http.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DrugQuestionControllerTest {
    private final DrugAnswerService service = mock(DrugAnswerService.class);
    private final org.springframework.test.web.servlet.MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new DrugQuestionController(service))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
    private final String url = "/api/drugs/198601285/questions";

    @Test
    void returnsAnswerAndDatabaseSource() throws Exception {
        when(service.answer(eq("198601285"), any())).thenReturn(new DrugAnswerResponse("198601285",
                "보관 방법?", "보관 안내 [S1]", List.of(new DrugAnswerSource("S1", 4, "198601285",
                "가상제품", "가상업체", "STORAGE", "보관법", 0, "보관 원문", 0.8,
                "https://example.test/source", null, 1))));
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"보관 방법?\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.answer").value("보관 안내 [S1]"))
                .andExpect(jsonPath("$.sources[0].sourceId").value("S1"))
                .andExpect(jsonPath("$.sources[0].itemSeq").value("198601285"))
                .andExpect(jsonPath("$.sources[0].sectionLabel").value("보관법"))
                .andExpect(jsonPath("$.sources[0].content").value("보관 원문"));
    }

    @Test
    void rejectsInvalidQuestionsAndLimits() throws Exception {
        for (String body : List.of("{}", "{\"question\":\" \"}",
                "{\"question\":\"" + "가".repeat(1001) + "\"}",
                "{\"question\":\"질문\",\"topK\":0}", "{\"question\":\"질문\",\"topK\":6}")) {
            mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void mapsModelAndSearchErrors() throws Exception {
        var errors = List.of(new AnswerGenerationException(), new ChatUnavailableException(new RuntimeException()),
                new DrugEmbeddingException(HttpStatus.NOT_FOUND, "DRUG_NOT_FOUND", "없음"),
                new DrugEmbeddingException(HttpStatus.CONFLICT, "DRUG_SEARCH_NOT_READY", "임베딩 필요"));
        int[] statuses = {502, 503, 404, 409};
        String[] codes = {"INVALID_AI_RESPONSE", "CHAT_UNAVAILABLE", "DRUG_NOT_FOUND", "DRUG_SEARCH_NOT_READY"};
        for (int i = 0; i < errors.size(); i++) {
            when(service.answer(eq("198601285"), any())).thenThrow(errors.get(i));
            mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"질문\"}"))
                    .andExpect(status().is(statuses[i])).andExpect(jsonPath("$.code").value(codes[i]));
        }
    }
}
