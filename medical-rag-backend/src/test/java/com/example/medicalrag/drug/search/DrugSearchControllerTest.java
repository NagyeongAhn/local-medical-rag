package com.example.medicalrag.drug.search;

import com.example.medicalrag.common.error.GlobalExceptionHandler;
import com.example.medicalrag.drug.embedding.DrugEmbeddingException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DrugSearchControllerTest {
    private final DrugSearchService service = mock(DrugSearchService.class);
    private final org.springframework.test.web.servlet.MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new DrugSearchController(service))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void returnsSearchMetadata() throws Exception {
        when(service.search(eq("1"), any())).thenReturn(List.of(new DrugChunkSearchResponse(
                4, "1", "가상제품", "업체", "STORAGE", "보관법", 0, "보관 내용", 0.8, "출처", null, 1)));
        mvc.perform(post("/api/drugs/1/search").contentType(MediaType.APPLICATION_JSON)
                .content("{\"query\":\"보관 방법\",\"topK\":3}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].sectionLabel").value("보관법"))
                .andExpect(jsonPath("$[0].similarity").value(0.8));
    }

    @Test
    void rejectsInvalidRequestsBeforeCallingService() throws Exception {
        for (String body : List.of("{}", "{\"query\":\" \"}", "{\"query\":\"질문\",\"topK\":0}",
                "{\"query\":\"질문\",\"topK\":21}", "{\"query\":\"" + "가".repeat(1001) + "\"}")) {
            mvc.perform(post("/api/drugs/1/search").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void returnsMissingAndNotReadyErrors() throws Exception {
        for (var status : List.of(HttpStatus.NOT_FOUND, HttpStatus.CONFLICT)) {
            String code = status == HttpStatus.NOT_FOUND ? "DRUG_NOT_FOUND" : "DRUG_SEARCH_NOT_READY";
            when(service.search(eq("1"), any())).thenThrow(new DrugEmbeddingException(status, code, "안내"));
            mvc.perform(post("/api/drugs/1/search").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"query\":\"질문\"}"))
                    .andExpect(status().is(status.value())).andExpect(jsonPath("$.code").value(code));
        }
    }
}
