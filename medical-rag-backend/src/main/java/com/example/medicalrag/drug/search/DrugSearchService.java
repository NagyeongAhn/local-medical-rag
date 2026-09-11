package com.example.medicalrag.drug.search;

import com.example.medicalrag.ai.EmbeddingService;
import com.example.medicalrag.ai.EmbeddingUnavailableException;
import com.example.medicalrag.drug.embedding.DrugVectorRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.Arrays;
import java.util.List;

@Service
public class DrugSearchService {
    private final DrugVectorRepository repository;
    private final EmbeddingService embeddings;
    private final String model;

    public DrugSearchService(DrugVectorRepository repository, EmbeddingService embeddings,
                            @Value("${spring.ai.ollama.embedding.model}") String model) {
        this.repository = repository;
        this.embeddings = embeddings;
        this.model = model;
    }

    public List<DrugChunkSearchResponse> search(String itemSeq, DrugChunkSearchRequest request) {
        repository.requireSearchReady(itemSeq, model);
        // 외부 모델 호출 동안 DB 트랜잭션을 유지하지 않습니다.
        float[] vector = embeddings.embed(request.query());
        if (vector.length != 1024) throw new EmbeddingUnavailableException();
        return repository.search(itemSeq, model, Arrays.toString(vector), request.limit());
    }

    public List<DrugChunkSearchResponse> searchAll(DrugChunkSearchRequest request) {
        repository.requireGlobalSearchReady(model);
        // 외부 모델 호출 동안 DB 트랜잭션을 유지하지 않습니다.
        float[] vector = embeddings.embed(request.query());
        if (vector.length != 1024) throw new EmbeddingUnavailableException();
        return repository.searchAll(model, Arrays.toString(vector), request.limit());
    }
}
