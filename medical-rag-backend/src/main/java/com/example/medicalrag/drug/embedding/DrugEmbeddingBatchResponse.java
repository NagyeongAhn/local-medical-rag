package com.example.medicalrag.drug.embedding;

import java.util.List;

public record DrugEmbeddingBatchResponse(
        String model,
        int dimensions,
        int selectedCount,
        int embeddedCount,
        int skippedCount,
        int chunkCount,
        long remainingCount,
        boolean hasNext,
        List<String> embeddedItemSeqs,
        List<String> skippedItemSeqs
) {}
