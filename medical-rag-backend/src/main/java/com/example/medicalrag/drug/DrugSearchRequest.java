package com.example.medicalrag.drug;

import jakarta.validation.constraints.*;

public record DrugSearchRequest(
        @Size(max = 200, message = "제품명은 200자 이하로 입력해 주세요.") String itemName,
        @Pattern(regexp = "[0-9]{1,20}", message = "품목기준코드는 숫자로 입력해 주세요.") String itemSeq,
        @Min(1) @Max(99999) Integer pageNo,
        @Min(1) @Max(100) Integer numOfRows
) {
    public int page() { return pageNo == null ? 1 : pageNo; }
    public int size() { return numOfRows == null ? 10 : numOfRows; }
}
