package com.example.medicalrag.ai;

import com.example.medicalrag.common.error.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class EmbeddingConnectionControllerTest {

    private final EmbeddingService service = mock(EmbeddingService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new EmbeddingConnectionController(service, "bge-m3"))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void returnsModelDimensionAndLimitedPreview() throws Exception {
        float[] vector = new float[1024];
        vector[0] = 0.5f;
        when(service.embed(anyString())).thenReturn(vector);

        mvc.perform(get("/api/ollama/embedding/test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.model").value("bge-m3"))
                .andExpect(jsonPath("$.dimensions").value(1024))
                .andExpect(jsonPath("$.preview.length()").value(5))
                .andExpect(jsonPath("$.preview[0]").value(0.5));
    }

    @Test
    void returnsServiceUnavailableWhenModelCannotBeCalled() throws Exception {
        when(service.embed(anyString())).thenThrow(new EmbeddingUnavailableException());

        mvc.perform(get("/api/ollama/embedding/test"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("EMBEDDING_UNAVAILABLE"))
                .andExpect(jsonPath("$.timestamp").exists());
    }
}
