package com.example.medicalrag.drug.answer;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/drugs/questions")
@RequiredArgsConstructor
public class GlobalDrugQuestionController {
    private final GlobalDrugAnswerService service;

    @PostMapping
    public GlobalDrugAnswerResponse ask(@Valid @RequestBody DrugQuestionRequest request) {
        return service.answer(request);
    }
}
