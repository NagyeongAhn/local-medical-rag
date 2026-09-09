package com.example.medicalrag.ai;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class EmbeddingService {

    private final EmbeddingModel embeddingModel;

    // 청크와 질문 모두 이 메서드를 사용해 같은 모델로 변환합니다.
    public float[] embed(String text) {
        if (!StringUtils.hasText(text)) {
            throw new IllegalArgumentException("임베딩할 텍스트가 필요합니다.");
        }

        float[] vector;
        try {
            vector = embeddingModel.embed(text.strip());
        } catch (RuntimeException exception) {
            throw new EmbeddingUnavailableException(exception);
        }

        if (vector == null || vector.length == 0) {
            throw new EmbeddingUnavailableException();
        }
        boolean hasNonZeroValue = false;
        for (float value : vector) {
            if (!Float.isFinite(value)) {
                throw new EmbeddingUnavailableException();
            }
            hasNonZeroValue |= value != 0;
        }
        if (!hasNonZeroValue) {
            throw new EmbeddingUnavailableException();
        }
        return vector;
    }
}
