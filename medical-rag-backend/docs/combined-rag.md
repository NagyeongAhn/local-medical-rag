# 의료문서·의약품 결합 RAG

사용자가 선택한 의료문서와 사용자가 지정한 한 의약품의 식약처 자료를 비교합니다.
환자의 질환·과거력·알레르기·현재 복용약과 의약품의 경고·주의사항·상호작용 사이에서
직접 충돌하는 근거가 있는지 Qwen이 분류하고 답변과 인용 정보를 반환합니다.

## 사전 조건

- 선택한 의료문서의 청크 임베딩이 완료되어 있어야 합니다.
- 확인할 의약품이 저장되고 임베딩되어 있어야 합니다.
- Ollama에서 bge-m3와 설정된 Qwen 채팅 모델을 사용할 수 있어야 합니다.

## Postman

`POST http://localhost:8080/api/rag/questions`

Header: `Content-Type: application/json`

```json
{
  "documentId": "업로드한-문서-UUID",
  "itemSeq": "198601285",
  "question": "이 환자가 파메콘정을 먹어도 되나요?",
  "documentTopK": 3,
  "drugTopK": 7
}
```

itemSeq는 제품명이 비슷한 의약품을 혼동하지 않도록 필수로 받습니다.
documentTopK는 1~5, drugTopK는 1~10이며 생략하면 3과 7을 사용합니다.
먼저 환자 안전 정보에 맞춘 검색어로 의료문서를 검색합니다. 그 결과와 질문을 결합해 다시
임베딩하고 지정된 의약품 안에서 경고·주의사항·상호작용 청크를 검색합니다.

의료문서 인용은 `M1`, `M2`, 의약품 인용은 `D1`, `D2` 형식입니다.
응답 sources의 sourceType은 각각 `MEDICAL_DOCUMENT`, `DRUG`이며 실제 답변에
인용된 DB 근거만 최초 인용 순서로 반환됩니다.

응답의 evidenceStatus는 다음 셋 중 하나입니다.

- `CONFLICT_FOUND`: 두 자료에서 직접 대응하는 금기·주의·상호작용 근거를 찾음
- `NO_CONFLICT_FOUND_IN_PROVIDED_DATA`: 제공 자료에서 충돌 근거를 찾지 못함. 안전하다는 판정은 아님
- `INSUFFICIENT_INFORMATION`: 환자 정보 또는 의약품 안전 정보가 부족함

이 기능은 복용 가능 여부를 확정하거나 처방하지 않습니다. 제공된 자료의 충돌 근거를 찾아
사용자가 의사나 약사에게 확인할 내용을 보여주는 기능입니다. 서버는 상태 형식과 출처 ID를 검증하지만,
답변 문장의 의미가 실제 근거와 완전히 일치하는지는 이후 평가 단계에서 추가 검증해야 합니다.

## 주요 오류

- 400 INVALID_REQUEST: documentId, 질문 또는 topK가 잘못됨
- 404 DOCUMENT_NOT_FOUND: 선택한 의료문서가 없음
- 409 DOCUMENT_NOT_INDEXED: 선택한 의료문서 임베딩이 준비되지 않음
- 404 DRUG_NOT_FOUND: 지정한 품목기준코드가 없음
- 409 DRUG_SEARCH_NOT_READY: 지정한 의약품 임베딩이 준비되지 않음
- 503 EMBEDDING_UNAVAILABLE / CHAT_UNAVAILABLE: Ollama 모델 호출 실패
- 502 INVALID_AI_RESPONSE: 빈 답변, 잘린 답변, 인용 누락 또는 존재하지 않는 인용
