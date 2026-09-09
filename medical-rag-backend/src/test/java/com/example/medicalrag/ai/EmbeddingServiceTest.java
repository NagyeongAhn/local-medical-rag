package com.example.medicalrag.ai;

import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmbeddingServiceTest {

    private final EmbeddingModel model = mock(EmbeddingModel.class);
    private final EmbeddingService service = new EmbeddingService(model);

    @Test
    void embedsKoreanTextAndPreservesVector() {
        float[] vector = {0.1f, -0.2f, 0.3f};
        when(model.embed("검사 결과를 확인합니다.")).thenReturn(vector);

        assertArrayEquals(vector, service.embed("  검사 결과를 확인합니다.  "));
        verify(model).embed("검사 결과를 확인합니다.");
    }

    @Test
    void rejectsBlankInputWithoutCallingModel() {
        assertThrows(IllegalArgumentException.class, () -> service.embed(null));
        assertThrows(IllegalArgumentException.class, () -> service.embed(" \n\t "));
        verifyNoInteractions(model);
    }

    @Test
    void wrapsProviderFailureAndPreservesCause() {
        var cause = new IllegalStateException("model missing");
        when(model.embed("검사 결과")).thenThrow(cause);

        var exception = assertThrows(EmbeddingUnavailableException.class,
                () -> service.embed("검사 결과"));
        assertSame(cause, exception.getCause());
    }

    @Test
    void rejectsInvalidVectors() {
        float[][] invalidVectors = {null, {}, {0, 0}, {Float.NaN}, {Float.POSITIVE_INFINITY}};
        for (float[] vector : invalidVectors) {
            when(model.embed("검사 결과")).thenReturn(vector);
            assertThrows(EmbeddingUnavailableException.class, () -> service.embed("검사 결과"));
        }
    }
}
