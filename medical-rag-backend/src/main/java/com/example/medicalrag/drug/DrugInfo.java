package com.example.medicalrag.drug;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// 식약처 원본 항목명을 유지합니다. 값이 없는 항목은 null로 반환합니다.
@JsonIgnoreProperties(ignoreUnknown = true)
public record DrugInfo(String itemSeq, String itemName, String entpName,
                       String efcyQesitm, String useMethodQesitm,
                       String atpnWarnQesitm, String atpnQesitm,
                       String intrcQesitm, String seQesitm, String depositMethodQesitm,
                       String openDe, String updateDe, String itemImage) {
}
