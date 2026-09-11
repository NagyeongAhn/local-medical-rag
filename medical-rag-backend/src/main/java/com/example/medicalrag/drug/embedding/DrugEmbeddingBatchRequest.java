package com.example.medicalrag.drug.embedding;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record DrugEmbeddingBatchRequest(
        @Min(value = 1, message = "batchSize는 1 이상이어야 합니다.")
        @Max(value = 100, message = "batchSize는 100 이하여야 합니다.") Integer batchSize
) {
    public int limit() { return batchSize == null ? 10 : batchSize; }
}
