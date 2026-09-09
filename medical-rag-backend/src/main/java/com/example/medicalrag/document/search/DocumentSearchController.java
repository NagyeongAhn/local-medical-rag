package com.example.medicalrag.document.search;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/documents/{id}")
@RequiredArgsConstructor
public class DocumentSearchController {
    private final DocumentVectorService service;

    @PostMapping("/embeddings")
    public DocumentEmbeddingResponse index(@PathVariable("id") UUID documentId) {
        return service.index(documentId);
    }

    @PostMapping("/search")
    public List<ChunkSearchResponse> search(@PathVariable("id") UUID documentId,
                                           @Valid @RequestBody ChunkSearchRequest request) {
        return service.search(documentId, request);
    }
}
