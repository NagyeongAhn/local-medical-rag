# 의약품 청크 검색

저장된 특정 의약품 안에서 질문과 관련된 청크를 코사인 유사도순으로 조회합니다.
질문도 저장 시 사용한 임베딩 모델(bge-m3, 1024차원)로 변환합니다.
이 API는 청크 검색까지 수행하며, Qwen 답변 생성은 다음 단계입니다.

## Postman 확인

백엔드를 재시작하고, 해당 의약품의 `POST /api/drugs/{itemSeq}/embeddings`를 먼저 완료합니다.
이미 현재 데이터로 임베딩했다면 다시 생성할 필요는 없습니다.

`POST http://localhost:8080/api/drugs/198601285/search`

Body → raw → JSON:

```json
{
  "query": "파메콘정 보관 방법은?",
  "topK": 3
}
```

응답은 배열이며 각 결과에 chunkId, itemSeq, itemName, entpName, section,
sectionLabel, chunkIndex, content, similarity, sourceUrl, sourceUpdateDate,
contentVersion이 포함됩니다. 보관법 청크가 상위에 검색되는지 확인합니다.
유사도는 정답 확률이나 근거 충분성 점수가 아닙니다. 관련성이 낮아도 최대 topK개를 반환합니다.
sourceUrl은 저장된 출처 URL이며 현재 적재 방식에서는 공공데이터포털 API 안내 페이지입니다.

- query: 필수, 공백 불가, 최대 1000자
- topK: 생략 시 5, 허용 범위 1~20; 청크가 적으면 그 개수만 반환
- 400: 잘못된 요청값
- 404 / DRUG_NOT_FOUND: 저장된 의약품 없음
- 409 / DRUG_SEARCH_NOT_READY: 임베딩 없음, 모델 불일치 또는 원문 변경으로 무효화됨
- 503: 임베딩 모델 호출 실패 또는 잘못된 벡터 응답

검색은 지정한 품목만 대상으로 합니다. 다른 의약품을 검색하려면 그 품목도 임베딩해야 합니다.
원문 갱신과 검색이 겹쳐도 준비 상태와 결과는 하나의 DB 스냅샷에서 읽습니다.

## 자동 테스트

서비스·컨트롤러 테스트는 DB/Ollama 없이 실행할 수 있습니다.

```bash
./gradlew test --tests 'com.example.medicalrag.drug.search.*'
```

실제 pgvector 정렬·격리·갱신 검증은 DrugVectorRepositoryIntegrationTest에 있습니다.
이 테스트는 MEDICAL_RAG_TEST_DB_URL이 설정된 경우에만 실행되며 전용 테스트 DB에서 실행합니다.
