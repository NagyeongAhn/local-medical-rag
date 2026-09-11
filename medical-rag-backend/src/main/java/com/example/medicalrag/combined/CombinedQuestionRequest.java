package com.example.medicalrag.combined;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CombinedQuestionRequest(
        @NotNull(message = "의료문서 ID를 입력해 주세요.") UUID documentId,
        @NotBlank(message = "확인할 의약품의 품목기준코드를 입력해 주세요.") String itemSeq,
        @NotBlank(message = "질문을 입력해 주세요.")
        @Size(max = 1000, message = "질문은 1000자 이하로 입력해 주세요.") String question,
        @Min(value = 1, message = "documentTopK는 1 이상이어야 합니다.")
        @Max(value = 5, message = "documentTopK는 5 이하여야 합니다.") Integer documentTopK,
        @Min(value = 1, message = "drugTopK는 1 이상이어야 합니다.")
        @Max(value = 10, message = "drugTopK는 10 이하여야 합니다.") Integer drugTopK
) {
    public int documentLimit() { return documentTopK == null ? 3 : documentTopK; }
    public int drugLimit() { return drugTopK == null ? 7 : drugTopK; }
}
