package com.example.medicalrag.drug.answer;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/drugs/{itemSeq}/questions")
@RequiredArgsConstructor
public class DrugQuestionController {
    private final DrugAnswerService service;

    @PostMapping
    public DrugAnswerResponse ask(@PathVariable("itemSeq") String itemSeq,
                                  @Valid @RequestBody DrugQuestionRequest request) {
        return service.answer(itemSeq, request);
    }
}
