package com.example.medicalrag.drug.embedding;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/drugs/{itemSeq}")
@RequiredArgsConstructor
public class DrugEmbeddingController {
    private final DrugEmbeddingService service;
    private final DrugVectorRepository repository;

    @PostMapping("/embeddings")
    public DrugEmbeddingService.Result embed(@PathVariable("itemSeq") String itemSeq) {
        return service.embed(itemSeq);
    }

    @GetMapping("/chunks")
    public List<DrugVectorRepository.ChunkView> chunks(@PathVariable("itemSeq") String itemSeq) {
        return repository.findChunks(itemSeq);
    }
}
