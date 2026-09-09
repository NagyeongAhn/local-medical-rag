package com.example.medicalrag.document.search;

import jakarta.validation.constraints.*;

public record ChunkSearchRequest(
        @NotBlank(message = "질문을 입력해 주세요.")
        @Size(max = 1000, message = "질문은 1000자 이하로 입력해 주세요.") String query,
        @Min(1) @Max(20) Integer topK
) {
    public int limit() { return topK == null ? 5 : topK; }
}
