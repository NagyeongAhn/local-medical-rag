package com.example.medicalrag.document.search;

import java.util.UUID;

public record DocumentEmbeddingResponse(UUID documentId, String model, int dimensions, int chunkCount) {
}
