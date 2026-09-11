package com.example.medicalrag.drug.embedding;

import com.example.medicalrag.common.error.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DrugEmbeddingBatchControllerTest {
    private final DrugEmbeddingBatchService service = mock(DrugEmbeddingBatchService.class);
    private final org.springframework.test.web.servlet.MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new DrugEmbeddingBatchController(service))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
    private final String url = "/api/drugs/embeddings/batch";

    @Test
    void acceptsBodyOrUsesDefaultAndReturnsProgress() throws Exception {
        when(service.embedNext(any())).thenReturn(new DrugEmbeddingBatchResponse(
                "bge-m3", 1024, 2, 2, 0, 8, 10, true, List.of("1", "2"), List.of()));

        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"batchSize\":2}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.embeddedCount").value(2))
                .andExpect(jsonPath("$.remainingCount").value(10))
                .andExpect(jsonPath("$.hasNext").value(true));
        mvc.perform(post(url)).andExpect(status().isOk());

        verify(service).embedNext(new DrugEmbeddingBatchRequest(2));
        verify(service).embedNext(new DrugEmbeddingBatchRequest(null));
    }

    @Test
    void rejectsInvalidBatchSizes() throws Exception {
        for (String body : List.of("{\"batchSize\":0}", "{\"batchSize\":101}")) {
            mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
        verifyNoInteractions(service);
    }
}
