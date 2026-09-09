package com.example.medicalrag.ai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;

@RestController
@RequestMapping("/api/ollama")
public class EmbeddingConnectionController {

    private final EmbeddingService embeddingService;
    private final String modelName;

    public EmbeddingConnectionController(
            EmbeddingService embeddingService,
            @Value("${spring.ai.ollama.embedding.model}") String modelName
    ) {
        this.embeddingService = embeddingService;
        this.modelName = modelName;
    }

    @GetMapping("/embedding/test")
    public EmbeddingTestResponse test() {
        float[] vector = embeddingService.embed("의료 문서 검색을 위한 임베딩 연결 테스트입니다.");
        return new EmbeddingTestResponse(
                "UP",
                modelName,
                vector.length,
                Arrays.copyOf(vector, Math.min(5, vector.length))
        );
    }
}
