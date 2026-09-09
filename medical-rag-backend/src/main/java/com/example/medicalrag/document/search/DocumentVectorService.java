package com.example.medicalrag.document.search;

import com.example.medicalrag.ai.EmbeddingService;
import com.example.medicalrag.ai.EmbeddingUnavailableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
public class DocumentVectorService {
    // V3의 vector(1024)와 일치해야 합니다. 모델 변경 시 재임베딩이 필요합니다.
    private static final int DIMENSIONS = 1024;
    private final EmbeddingService embeddingService;
    private final ChunkVectorRepository repository;
    private final String model;

    public DocumentVectorService(EmbeddingService embeddingService, ChunkVectorRepository repository,
                                 @Value("${spring.ai.ollama.embedding.model}") String model) {
        this.embeddingService = embeddingService;
        this.repository = repository;
        this.model = model;
    }

    public DocumentEmbeddingResponse index(UUID documentId) {
        var chunks = repository.findChunks(documentId);
        var embeddings = new ArrayList<ChunkVectorRepository.ChunkEmbedding>();
        for (var chunk : chunks) {
            embeddings.add(new ChunkVectorRepository.ChunkEmbedding(chunk.id(), vector(chunk.content())));
        }
        repository.saveAll(documentId, model, embeddings);
        return new DocumentEmbeddingResponse(documentId, model, DIMENSIONS, embeddings.size());
    }

    public List<ChunkSearchResponse> search(UUID documentId, ChunkSearchRequest request) {
        repository.requireSearchReady(documentId, model);
        return repository.search(documentId, model, vector(request.query()), request.limit());
    }

    private String vector(String text) {
        float[] vector = embeddingService.embed(text);
        if (vector.length != DIMENSIONS) throw new EmbeddingUnavailableException();
        return Arrays.toString(vector);
    }
}
