package com.example.medicalrag.drug;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/drugs/import")
@RequiredArgsConstructor
public class DrugImportController {
    private final DrugImportService service;

    @PostMapping
    public DrugImportResponse importPage(@Valid @RequestBody DrugSearchRequest request) {
        return service.importPage(request);
    }
}
