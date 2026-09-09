package com.example.medicalrag.ai;

public record EmbeddingTestResponse(
        String status,
        String model,
        int dimensions,
        float[] preview
) {
}
