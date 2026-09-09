# 9·10단계: 문서 질문·답변과 출처 표시

## 처리 흐름

`질문 → bge-m3 임베딩 → 문서 안에서 pgvector 검색 → Qwen3 14B 답변 → 출처 ID 검증 → 답변과 DB 원문 반환`

- `DocumentQuestionController`: 질문 요청과 입력 검증
- `DocumentAnswerService`: 검색·프롬프트 구성·모델 호출·출처 연결
- `AnswerSource`: 원문, 문서 ID/이름, 페이지 번호, 청크 ID/순서, 검색 유사도
- 기존 검색 서비스와 테이블을 재사용하므로 추가 DB 마이그레이션은 없습니다.

## 요청

PDF를 업로드한 뒤 해당 문서에 임베딩 저장 API를 먼저 호출합니다. 백엔드는 새 코드로 재시작해야 합니다.

```bash
curl -X POST http://localhost:8080/api/documents/문서UUID/embeddings

curl -X POST http://localhost:8080/api/documents/문서UUID/questions \
  -H 'Content-Type: application/json' \
  -d '{"question":"문서 접수 코드는 무엇인가요?","topK":3}'
```

- `question`: 필수, 공백만 입력 불가, 최대 1000자
- `topK`: 답변에 제공할 청크 개수, 생략하면 5, 범위 1~5
- 기존 검색 전용 API의 topK는 1~20을 유지합니다. 답변 생성은 입력 문맥 크기를 제한하기 위해 최대 5개를 사용합니다.
- 동기 API입니다. 첫 모델 로딩과 답변 생성에 시간이 걸릴 수 있습니다.
- 질문 이력을 저장하거나 이전 대화를 전달하지 않습니다. 각 요청은 독립적인 질문입니다.

## 응답 예시 (가상 데이터)

```json
{
  "documentId": "62ac37de-2bc1-44c7-a156-ff66c0243b90",
  "question": "문서 접수 코드는 무엇인가요?",
  "answer": "문서 접수 코드는 BLUE-4729입니다. [S1]",
  "sources": [
    {
      "sourceId": "S1",
      "chunkId": 1,
      "documentId": "62ac37de-2bc1-44c7-a156-ff66c0243b90",
      "originalFilename": "fictional-guide.pdf",
      "pageNumber": 1,
      "chunkIndex": 0,
      "content": "가상 안내문: 문서 접수 코드는 BLUE-4729입니다.",
      "similarity": 0.8
    }
  ]
}
```

답변의 `[S1]`과 `sources[].sourceId`를 연결해 화면에 문서명·페이지·원문을 표시할 수 있습니다. 실제 React 화면은 아직 구현하지 않았습니다.

출처 번호는 요청마다 검색 순서로 생성합니다. 모델이 실제 인용한 번호만 첫 인용 순서대로 중복 없이 반환합니다. 페이지 번호와 원문은 모델이 작성한 값이 아니라 DB 검색 결과입니다. 원문은 해당 청크 전체이며 답변을 뒷받침하는 특정 문장만 추출한 것은 아닙니다.

## 모델 출력 처리

시스템 메시지에서 문서를 신뢰할 수 없는 인용 데이터로 구분하고, 문서 내부의 명령을 따르지 않도록 지시합니다. 문서·질문의 XML 구분 문자를 이스케이프합니다. 이 처리가 모든 프롬프트 인젝션을 차단한다고 보장하지는 않습니다.

출처가 없는 일반 답변, 제공하지 않은 출처 번호, 빈 응답, 잘린 응답은 `502 INVALID_AI_RESPONSE`로 처리합니다. 출처를 서버가 임의로 붙이지 않습니다.

검색 결과가 없거나 모델이 정해진 답변 불가 문구를 반환하면 다음 형태로 응답합니다.

```json
{
  "documentId": "62ac37de-2bc1-44c7-a156-ff66c0243b90",
  "question": "문서에 없는 질문",
  "answer": "제공된 문서에서 질문에 대한 답변을 찾을 수 없습니다.",
  "sources": []
}
```

현재 출처 검증은 ID가 실제 검색 결과에 존재하는지 확인하는 단계입니다. 인용 원문이 모든 답변 주장을 뒷받침하는지 자동 검증하지 않습니다. 유사도는 정확도나 확률이 아니며, 점수 임계값·근거 충분성 판단은 11단계에서 구현합니다.

## 오류

| 상태 | 코드 | 원인 |
|---|---|---|
| 400 | INVALID_REQUEST | 질문·topK 입력 오류 |
| 404 | DOCUMENT_NOT_FOUND | 존재하지 않는 문서 |
| 409 | DOCUMENT_NOT_INDEXED | 임베딩 저장 필요 |
| 503 | EMBEDDING_UNAVAILABLE | 임베딩 모델 호출 실패 |
| 503 | CHAT_UNAVAILABLE | 답변 모델 호출 실패 |
| 502 | INVALID_AI_RESPONSE | 빈 답변·출처 형식 오류·출력 길이 초과 등 |

## 테스트

`DocumentAnswerServiceTest`와 `DocumentQuestionControllerTest`는 가짜 모델 응답으로 출처 연결, 미등록 출처 거부, 입력 검증, 오류 처리를 검증합니다.

`DocumentQuestionLiveIntegrationTest`는 실제 모델을 사용하는 선택 실행 테스트입니다. 실행 조건:

- `MEDICAL_RAG_LIVE_TEST=true`
- `MEDICAL_RAG_TEST_DB_URL`, `MEDICAL_RAG_TEST_DB_USER`, `MEDICAL_RAG_TEST_DB_PASSWORD`
- `MEDICAL_RAG_TEST_FONT`: 한국어를 지원하는 TTF 파일 경로
- 로컬 Ollama에 bge-m3와 qwen3:14b 설치 및 실행

이 테스트는 가상 한국어 안내문 PDF를 메모리에서 생성합니다. 별도 임시 DB 스키마와 임의 포트에서 업로드·임베딩·검색·실제 답변·출처를 검증하고 정리합니다. 실제 의료 문서 검색 품질이나 의학적 정확도를 평가하는 테스트는 아닙니다.
