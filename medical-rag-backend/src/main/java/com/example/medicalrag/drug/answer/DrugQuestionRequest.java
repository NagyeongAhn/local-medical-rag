package com.example.medicalrag.drug.answer;

import jakarta.validation.constraints.*;

public record DrugQuestionRequest(
        @NotBlank(message = "질문을 입력해 주세요.")
        @Size(max = 1000, message = "질문은 1000자 이하로 입력해 주세요.") String question,
        @Min(1) @Max(value = 5, message = "답변 생성의 topK는 5 이하여야 합니다.") Integer topK
) {
    public int limit() { return topK == null ? 5 : topK; }
}
