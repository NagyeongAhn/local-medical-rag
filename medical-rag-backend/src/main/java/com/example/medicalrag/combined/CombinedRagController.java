package com.example.medicalrag.combined;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rag/questions")
@RequiredArgsConstructor
public class CombinedRagController {
    private final CombinedRagService service;

    @PostMapping
    public CombinedAnswerResponse ask(@Valid @RequestBody CombinedQuestionRequest request) {
        return service.answer(request);
    }
}
