package com.example.medicalrag.drug;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/drugs")
@RequiredArgsConstructor
public class DrugController {
    private final MfdsDrugClient client;

    @GetMapping
    public DrugSearchResponse search(@Valid @ModelAttribute DrugSearchRequest request) {
        return client.search(request);
    }
}
