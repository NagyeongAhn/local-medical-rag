package com.example.medicalrag.drug.search;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/drugs/search")
@RequiredArgsConstructor
public class GlobalDrugSearchController {
    private final DrugSearchService service;

    @PostMapping
    public List<DrugChunkSearchResponse> search(@Valid @RequestBody DrugChunkSearchRequest request) {
        return service.searchAll(request);
    }
}
