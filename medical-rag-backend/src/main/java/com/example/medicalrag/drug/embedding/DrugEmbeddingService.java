package com.example.medicalrag.drug.embedding;

import com.example.medicalrag.ai.EmbeddingService;
import com.example.medicalrag.ai.EmbeddingUnavailableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import java.util.ArrayList;
import java.util.Arrays;

@Service
public class DrugEmbeddingService {
    private final DrugVectorRepository repository;
    private final DrugChunkSplitter splitter;
    private final EmbeddingService embeddingService;
    private final String model;
    public record Result(String itemSeq, String model, int dimensions, int sectionCount, int chunkCount) {}

    public DrugEmbeddingService(DrugVectorRepository repository, DrugChunkSplitter splitter,
                                EmbeddingService embeddingService,
                                @Value("${spring.ai.ollama.embedding.model}") String model) {
        this.repository = repository; this.splitter = splitter;
        this.embeddingService = embeddingService; this.model = model;
    }

    public Result embed(String itemSeq) {
        var snapshot = repository.find(itemSeq);
        var chunks = splitter.split(snapshot);
        if (chunks.isEmpty()) throw new DrugEmbeddingException(HttpStatus.CONFLICT, "DRUG_NO_CONTENT",
                "임베딩할 항목의 내용이 없습니다.");
        var embedded = new ArrayList<DrugVectorRepository.EmbeddedChunk>();
        for (var chunk : chunks) {
            float[] vector = embeddingService.embed(chunk.embeddingInput());
            if (vector.length != 1024) throw new EmbeddingUnavailableException();
            embedded.add(new DrugVectorRepository.EmbeddedChunk(chunk, Arrays.toString(vector)));
        }
        // 모델 호출이 모두 성공한 후 한 트랜잭션으로 교체합니다.
        repository.replace(snapshot, model, embedded);
        return new Result(itemSeq, model, 1024, (int) chunks.stream().map(DrugChunkSplitter.Chunk::section).distinct().count(), chunks.size());
    }
}
