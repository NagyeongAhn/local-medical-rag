package com.example.medicalrag.document.answer;

import java.util.List;
import java.util.UUID;

public record DocumentAnswerResponse(UUID documentId, String question, String answer,
                                     List<AnswerSource> sources) {
}
