# 의약품 질의응답과 근거

특정 의약품의 청크를 검색하고 Qwen에 전달하여 한국어 답변과 인용 근거를 반환합니다.
먼저 해당 품목을 적재하고 임베딩을 완료해야 합니다. Ollama에서 bge-m3와 설정된 채팅 모델이 실행 가능해야 합니다.

## Postman

백엔드를 재시작한 뒤 다음 요청을 보냅니다.

`POST http://localhost:8080/api/drugs/198601285/questions`

Body → raw → JSON (`Content-Type: application/json`):

```json
{
  "question": "파메콘정 보관 방법은?",
  "topK": 3
}
```

응답은 itemSeq, question, answer, sources 필드를 갖습니다.
answer에 붙은 `[S1]`은 sources의 `sourceId: "S1"`과 연결됩니다.
각 근거에는 chunkId, 제품명(itemName), 업체명(entpName), 항목(section/sectionLabel),
청크 순서(chunkIndex), 원문(content), 유사도(similarity), 출처(sourceUrl),
원본 갱신일(sourceUpdateDate), 데이터 버전(contentVersion)이 포함됩니다.
S 번호는 요청마다 검색 순서에 따라 부여하므로 고정된 청크 ID가 아닙니다.
실제 인용된 근거만 최초 인용 순서로 반환하고 중복 인용은 합칩니다.
출처 URL은 현재 적재된 공공데이터포털 API 안내 페이지이며 개별 제품 상세 페이지가 아닙니다.

## 처리 흐름과 제한

1. 질문을 bge-m3로 임베딩하고 지정한 품목의 청크를 검색합니다.
2. 최대 5개 청크의 제품명·업체명·항목·원문을 Qwen에 제공합니다.
3. Qwen이 답변과 인용 ID를 생성합니다.
4. 서버가 인용 ID를 검증하고 DB 검색 결과로 근거를 구성합니다.

question은 필수이며 최대 1000자, topK는 1~5이고 생략 시 5입니다.
자료에 답이 없다고 모델이 판단하면 `제공된 의약품 자료에서 질문에 대한 답변을 찾을 수 없습니다.`와 빈 sources를 반환합니다.
인용 검증은 출처 ID의 존재를 확인합니다. 모든 문장의 의미가 근거와 일치하는지나
근거가 충분한지는 아직 별도로 판정하지 않습니다. 유사도는 정답 확률이 아닙니다.

- 400 INVALID_REQUEST: 질문 또는 topK 오류
- 404 DRUG_NOT_FOUND: 저장된 품목 없음
- 409 DRUG_SEARCH_NOT_READY: 현재 모델로 임베딩 필요
- 503 EMBEDDING_UNAVAILABLE / CHAT_UNAVAILABLE: 모델 호출 실패
- 502 INVALID_AI_RESPONSE: 인용 누락·없는 출처 ID·빈 답변·잘린 답변 등

## 테스트

DB와 Ollama를 호출하지 않는 모의 테스트:

```bash
./gradlew test --tests 'com.example.medicalrag.drug.answer.*'
```

실제 생성 품질은 위 Postman 요청으로 answer와 sources.content를 비교하여 확인합니다.
