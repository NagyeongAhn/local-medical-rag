package com.example.medicalrag.drug.embedding;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/drugs/embeddings/batch")
@RequiredArgsConstructor
public class DrugEmbeddingBatchController {
    private final DrugEmbeddingBatchService service;

    @PostMapping
    public DrugEmbeddingBatchResponse embedNext(
            @Valid @RequestBody(required = false) DrugEmbeddingBatchRequest request) {
        return service.embedNext(request == null ? new DrugEmbeddingBatchRequest(null) : request);
    }
}
