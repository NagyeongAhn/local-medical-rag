package com.example.medicalrag.document.answer;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.UUID;

@RestController
@RequestMapping("/api/documents/{id}/questions")
@RequiredArgsConstructor
public class DocumentQuestionController {
    private final DocumentAnswerService service;

    @PostMapping
    public DocumentAnswerResponse ask(@PathVariable("id") UUID documentId,
                                       @Valid @RequestBody DocumentQuestionRequest request) {
        return service.answer(documentId, request);
    }
}
