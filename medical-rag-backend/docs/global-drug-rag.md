# 전체 의약품 RAG

품목기준코드를 지정하지 않고 현재 임베딩 모델로 완료된 전체 의약품 청크를 검색하고,
검색 결과를 Qwen에 전달해 답변과 인용 근거를 반환합니다.

전체 데이터가 현재 버전과 모델로 임베딩되어 있어야 합니다. 미처리 품목이 있으면
`409 DRUG_CORPUS_NOT_READY`와 남은 품목 수를 반환하므로 임베딩 배치를 먼저 완료합니다.

## 전체 청크 검색

`POST http://localhost:8080/api/drugs/search`

```json
{
  "query": "소화불량에 사용하는 의약품은?",
  "topK": 5
}
```

모든 최신 `drug_chunk`에서 코사인 유사도가 높은 순서로 최대 topK개를 반환합니다.
topK는 1~20이고 생략 시 5입니다. similarity는 정답 확률이나 근거 충분성 점수가 아닙니다.

## 전체 의약품 질의응답

`POST http://localhost:8080/api/drugs/questions`

```json
{
  "question": "소화불량에 사용하는 의약품은?",
  "topK": 5
}
```

topK는 1~5이고 생략 시 5입니다. Qwen에는 검색된 제품명, 품목기준코드, 업체명,
항목명과 원문만 전달합니다. 답변의 `[S1]`은 응답 `sources`의 `sourceId: "S1"`과 연결됩니다.
근거 정보는 모델 출력이 아니라 DB 검색 결과로 구성하며 실제 인용된 근거만 반환합니다.

검색 결과가 질문을 직접 뒷받침하지 않는다고 Qwen이 판단하면 정해진 답변과 빈 sources를 반환합니다.
서버는 없는 출처 ID, 인용 없는 답변, 빈 답변, 잘린 답변을 `502 INVALID_AI_RESPONSE`로 거부합니다.
현재 단계는 인용 ID의 유효성을 검사하며, 답변 내용과 근거의 의미 일치나 근거 충분성은 아직 별도로 판정하지 않습니다.

기존 특정 품목 API도 그대로 사용할 수 있습니다.

- `POST /api/drugs/{itemSeq}/search`
- `POST /api/drugs/{itemSeq}/questions`
