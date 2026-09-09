# 8단계: 청크 임베딩 저장 및 검색

## 역할과 구조

- `DocumentSearchController`: 임베딩 저장·검색 요청을 받습니다.
- `DocumentVectorService`: bge-m3로 청크·질문의 임베딩을 생성합니다.
- `ChunkVectorRepository`: JDBC로 pgvector 저장과 코사인 유사도 검색을 수행합니다.
- `V3__add_chunk_embeddings.sql`: 기존 청크 테이블에 벡터와 생성 정보를 추가합니다.

| 추가 컬럼 | 타입 | 의미 |
|---|---|---|
| embedding | vector(1024) | bge-m3가 생성한 벡터 |
| embedding_model | varchar(255) | 임베딩 생성 모델 이름 |
| embedded_at | timestamp with time zone | 저장 시각 |

새 컬럼은 임베딩 저장 전에는 모두 NULL입니다. 벡터는 청크 행에 저장하므로 문서 삭제 시 기존 외래 키의 ON DELETE CASCADE로 함께 삭제됩니다. JPA 엔티티는 기존 텍스트 저장에 사용하고, 추가된 벡터 컬럼은 JDBC로 관리합니다.

## 실행 순서

PostgreSQL과 Ollama를 실행하고 `ollama pull bge-m3`로 모델을 설치합니다. 백엔드를 재시작하면 Flyway가 V3를 적용합니다.

1. 기존 PDF 업로드 API로 문서·청크를 생성합니다.
2. 목록 API에서 문서 UUID를 확인합니다.
3. 임베딩 저장 API를 호출합니다. 청크가 이미 있는 기존 문서에도 호출할 수 있습니다.
4. 검색 API에 질문을 보냅니다.

청크 생성 기능을 추가하기 전에 업로드한 문서에는 청크가 없으므로 다시 업로드해야 합니다. PDF 업로드만으로 임베딩 저장이 자동 실행되지는 않습니다.

```bash
curl http://localhost:8080/api/documents

curl -X POST http://localhost:8080/api/documents/문서UUID/embeddings

curl -X POST http://localhost:8080/api/documents/문서UUID/search \
  -H 'Content-Type: application/json' \
  -d '{"query":"검사 결과는 무엇인가요?","topK":5}'
```

저장 성공 응답에는 `documentId`, `model`, `dimensions`, `chunkCount`가 포함됩니다.
검색은 `chunkId`, `documentId`, `originalFilename`, `pageNumber`, `chunkIndex`, `content`, `similarity`를 담은 배열을 반환합니다.

질문은 공백을 제외한 내용이 있어야 하며 입력 길이는 최대 1000자입니다. topK는 생략 시 5, 지정 시 1~20입니다.

## 저장·검색 동작

임베딩 생성은 동기 처리하므로 청크 수에 따라 요청 시간이 길어집니다. 모델 호출 중에는 DB 트랜잭션을 유지하지 않습니다. 모든 임베딩을 생성한 후 짧은 트랜잭션으로 저장하며, 실패하면 일부 벡터만 저장하지 않습니다. 재요청은 기존 벡터를 덮어씁니다.

검색 대상은 URL에서 지정한 문서입니다. 모든 청크가 현재 모델로 임베딩되어 있어야 합니다. 로그인에 따른 문서 소유권 검사는 아직 구현하지 않았습니다.

코사인 유사도 `1 - (embedding <=> query_vector)`가 높은 순서로 반환합니다. 동일한 점수는 청크 순서로 정렬합니다. 이 값은 의미적 유사도이며, 답변의 정확도나 근거 충분성을 나타내는 확률이 아닙니다. 관련 내용이 없어도 가까운 순서로 결과가 반환됩니다. 충분성 판단은 이후 단계입니다.

초기에는 문서 내 모든 벡터를 비교하는 정확 검색을 사용합니다. HNSW 등 근사 검색 인덱스는 데이터 규모와 검색 품질 평가 후 추가할 수 있습니다.

다른 모델로 변경하거나 같은 모델 태그의 실제 가중치를 바꾸면 문서 전체를 다시 임베딩해야 합니다. 차원이 바뀌면 DB 컬럼 마이그레이션도 필요합니다.

## 오류

| HTTP | code | 의미 |
|---|---|---|
| 400 | INVALID_REQUEST | 질문 또는 topK 입력 오류 |
| 404 | DOCUMENT_NOT_FOUND | 문서 없음 |
| 409 | DOCUMENT_NOT_INDEXED | 청크 없음, 임베딩 미완료 또는 모델 불일치 |
| 503 | EMBEDDING_UNAVAILABLE | 임베딩 호출 실패 또는 벡터 차원 불일치 |

## 검증

단위·API 테스트는 외부 서비스 없이 실행 가능합니다. `ChunkVectorRepositoryIntegrationTest`는 `MEDICAL_RAG_TEST_DB_URL`, `MEDICAL_RAG_TEST_DB_USER`, `MEDICAL_RAG_TEST_DB_PASSWORD`를 지정하면 실제 PostgreSQL에서 실행됩니다. pgvector 확장이 설치된 DB가 필요합니다. 임시 스키마에서 Flyway 마이그레이션·검색·롤백·삭제를 검증하고 해당 스키마를 정리합니다.

공식 pgvector 연산 설명: https://github.com/pgvector/pgvector#querying
