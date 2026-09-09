package com.example.medicalrag.document.search;

import java.util.UUID;

public record ChunkSearchResponse(long chunkId, UUID documentId, String originalFilename,
                                  int pageNumber, int chunkIndex, String content, double similarity) {
}
