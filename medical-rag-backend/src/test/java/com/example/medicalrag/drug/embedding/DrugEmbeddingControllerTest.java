package com.example.medicalrag.drug.embedding;

import com.example.medicalrag.common.error.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DrugEmbeddingControllerTest {
    @Test
    void returnsCountsAndMissingProductError() throws Exception {
        var service = mock(DrugEmbeddingService.class);
        var repository = mock(DrugVectorRepository.class);
        var mvc = MockMvcBuilders.standaloneSetup(new DrugEmbeddingController(service, repository))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        when(service.embed("1")).thenReturn(new DrugEmbeddingService.Result("1", "bge-m3", 1024, 2, 3));
        mvc.perform(post("/api/drugs/1/embeddings")).andExpect(status().isOk())
                .andExpect(jsonPath("$.chunkCount").value(3));
        when(repository.findChunks("missing")).thenThrow(new DrugEmbeddingException(HttpStatus.NOT_FOUND, "DRUG_NOT_FOUND", "없음"));
        mvc.perform(get("/api/drugs/missing/chunks")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DRUG_NOT_FOUND"));
    }
}
