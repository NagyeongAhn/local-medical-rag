# 의약품 한 페이지 적재

## 구현 구조

`DrugImportController → DrugImportService → MfdsDrugClient → DrugRepository → drug 테이블`

- `V4__create_drug_table.sql`: 백엔드 시작 시 Flyway가 테이블 생성
- `Drug`: 의약품 엔티티. 품목기준코드 `item_seq`가 기본 키
- `DrugRepository`: PostgreSQL `ON CONFLICT`로 신규 저장 또는 기존 품목 갱신
- `DrugImportService`: 외부 조회 후 한 페이지를 트랜잭션으로 저장
- `DrugImportController`: POST 요청 연결

## Postman 실행

백엔드를 새 코드로 재시작하고 다음 요청을 직접 실행합니다.

- Method: POST
- URL: `http://localhost:8080/api/drugs/import`
- Body: raw → JSON

```json
{
  "pageNo": 1,
  "numOfRows": 10
}
```

`Content-Type: application/json`으로 전송합니다. API 인증키는 `.env`에서 읽으므로 Postman에 넣지 않습니다.

제품명 또는 품목기준코드를 선택적으로 지정할 수 있습니다.

```json
{
  "itemName": "타이레놀",
  "pageNo": 1,
  "numOfRows": 10
}
```

빈 JSON `{}`은 기본 1페이지·10건입니다. pageNo는 1~99999, numOfRows는 1~100입니다.

## 응답 예시

다음 수치는 예시입니다. 전체 건수는 식약처 응답에 따라 달라집니다.

```json
{
  "pageNo": 1,
  "numOfRows": 10,
  "totalCount": 4780,
  "fetchedCount": 10,
  "savedCount": 10,
  "hasNext": true
}
```

- `fetchedCount`: 이번 요청에서 받은 항목 수
- `savedCount`: 이번 페이지에서 저장 또는 갱신한 고유 품목 수. 신규 추가 건수만 의미하지 않습니다.
- `hasNext`: 식약처 전체 건수 기준으로 다음 페이지가 있는지 표시

다음 페이지는 pageNo를 2, 3 등으로 바꾸어 직접 요청합니다. 이 API는 전체 페이지를 자동 순회하지 않습니다. 전체를 받을 때는 검색 조건 없이 같은 numOfRows를 유지하며 hasNext가 false가 될 때까지 호출하세요. 수집 중 원본 목록이 바뀌면 페이지 구성도 바뀔 수 있습니다.

같은 품목을 재요청하면 기존 행을 갱신하며 최초 created_at은 유지하고 fetched_at을 갱신합니다. 원본에서 값이 null로 바뀌면 DB에도 null을 반영합니다. 목록에서 사라진 제품을 자동 삭제하지 않습니다.

한 페이지의 모든 DB 저장이 성공해야 결과를 반환합니다. DB 오류 시 해당 페이지 전체가 롤백됩니다. 식약처 API 호출 실패 시 DB 저장을 시작하지 않습니다.

## DB 확인

```sql
SELECT item_seq, item_name, entp_name, source_update_date, fetched_at
FROM drug
ORDER BY fetched_at DESC, item_seq;

SELECT COUNT(*) FROM drug;
```

효능·사용법·주의사항 등 원문을 각각 컬럼에 보관합니다. source_payload는 현재 DrugInfo DTO의 JSON 스냅샷이며, 식약처 HTTP 원본 응답 전체는 아닙니다. source_open_date와 source_update_date는 제공된 날짜 문자열을 그대로 보존합니다. source_url은 공식 데이터셋 안내 페이지입니다.

현재 적재는 벡터 생성 없이 원문 저장까지만 수행합니다. 의약품 청크·임베딩·검색 연결은 다음 단계입니다.

## 테스트 범위

추가 테스트는 가짜 식약처 응답·Repository·트랜잭션을 사용해 필드 매핑, 중복 품목 처리, 실패 시 롤백 요청, 입력 검증을 확인합니다. 실제 테이블 마이그레이션과 DB 저장은 이 작업에서 실행하지 않았습니다. 사용자가 백엔드 재시작 및 Postman 요청으로 확인합니다.
