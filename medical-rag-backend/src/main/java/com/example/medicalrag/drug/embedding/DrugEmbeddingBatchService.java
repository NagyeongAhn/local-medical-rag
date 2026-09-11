package com.example.medicalrag.drug.embedding;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class DrugEmbeddingBatchService {
    private final DrugVectorRepository repository;
    private final DrugEmbeddingService embeddingService;
    private final DrugChunkSplitter splitter;
    private final String model;

    public DrugEmbeddingBatchService(DrugVectorRepository repository,
                                     DrugEmbeddingService embeddingService,
                                     DrugChunkSplitter splitter,
                                     @Value("${spring.ai.ollama.embedding.model}") String model) {
        this.repository = repository;
        this.embeddingService = embeddingService;
        this.splitter = splitter;
        this.model = model;
    }

    public DrugEmbeddingBatchResponse embedNext(DrugEmbeddingBatchRequest request) {
        List<String> selected = repository.findPendingItemSeqs(model, request.limit());
        var embedded = new ArrayList<String>();
        var skipped = new ArrayList<String>();
        int chunkCount = 0;

        for (String itemSeq : selected) {
            // 빈 자료는 모델을 호출하지 않고 현재 데이터 버전에 한해 완료 처리합니다.
            var snapshot = repository.find(itemSeq);
            if (splitter.split(snapshot).isEmpty()) {
                repository.markNoContent(snapshot);
                skipped.add(itemSeq);
                continue;
            }

            // 품목별 저장 트랜잭션이 끝난 뒤 다음 품목을 처리합니다.
            var result = embeddingService.embed(itemSeq);
            embedded.add(itemSeq);
            chunkCount += result.chunkCount();
        }

        long remaining = repository.countPending(model);
        return new DrugEmbeddingBatchResponse(model, 1024, selected.size(), embedded.size(),
                skipped.size(), chunkCount, remaining, remaining > 0,
                List.copyOf(embedded), List.copyOf(skipped));
    }
}
