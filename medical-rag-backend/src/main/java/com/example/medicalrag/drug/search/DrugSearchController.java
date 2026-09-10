package com.example.medicalrag.drug.search;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/drugs/{itemSeq}/search")
@RequiredArgsConstructor
public class DrugSearchController {
    private final DrugSearchService service;

    @PostMapping
    public List<DrugChunkSearchResponse> search(@PathVariable("itemSeq") String itemSeq,
                                               @Valid @RequestBody DrugChunkSearchRequest request) {
        return service.search(itemSeq, request);
    }
}
