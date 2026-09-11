package com.example.medicalrag.combined;

import com.example.medicalrag.document.search.ChunkSearchResponse;

import java.util.UUID;

public record CombinedDocumentSource(
        String sourceId,
        CombinedSourceType sourceType,
        long chunkId,
        UUID documentId,
        String originalFilename,
        int pageNumber,
        int chunkIndex,
        String content,
        double similarity
) implements CombinedAnswerSource {
    public static CombinedDocumentSource from(String sourceId, ChunkSearchResponse chunk) {
        return new CombinedDocumentSource(sourceId, CombinedSourceType.MEDICAL_DOCUMENT,
                chunk.chunkId(), chunk.documentId(), chunk.originalFilename(), chunk.pageNumber(),
                chunk.chunkIndex(), chunk.content(), chunk.similarity());
    }
}
