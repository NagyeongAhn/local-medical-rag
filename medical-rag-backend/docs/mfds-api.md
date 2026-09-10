# e약은요 API 조회

## 구조

`GET /api/drugs → DrugController → MfdsDrugClient → 식약처 e약은요 → DrugSearchResponse`

- `MfdsClientConfig`: 전용 RestClient, 연결 제한 5초·응답 제한 20초 설정
- `MfdsDrugClient`: 인증키·검색어 인코딩, API 호출, 응답 변환, 오류 처리
- `DrugSearchRequest`: 조회 조건과 입력 검증
- `DrugInfo`: 제품 하나의 정보, 식약처 원본 항목명 유지
- `DrugSearchResponse`: 페이지 번호, 페이지 크기, 전체 건수, 제품 목록

DB 저장이나 임베딩 생성은 실행하지 않습니다. 요청마다 식약처 API를 조회합니다.

## 인증키

백엔드 폴더의 `.env`에 `MFDS_SERVICE_KEY`를 넣고 재시작합니다. 따옴표·export는 붙이지 않습니다. Decoding 키를 권장하며, 이미 Encoding된 키도 퍼센트 인코딩을 먼저 해제한 뒤 한 번만 인코딩해서 전송합니다. 원래 키의 `+` 문자는 보존합니다.

키는 응답·예외 로그에 출력하지 않습니다. 원본 통신 예외는 키를 포함한 URL이 있을 수 있어 응답이나 예외 원인으로 전달하지 않습니다. HTTP 상세 디버그 로그를 활성화하면 요청 URL에 키가 포함될 수 있으므로 공유하지 마세요.

## 호출 예시

백엔드를 재시작한 다음 실행합니다. 사용자 요청에는 식약처 인증키를 넣지 않습니다.

```bash
# 첫 페이지에서 의약품 3건
curl 'http://localhost:8080/api/drugs?pageNo=1&numOfRows=3'

# 제품명 검색
curl -G 'http://localhost:8080/api/drugs' \
  --data-urlencode 'itemName=타이레놀' \
  --data-urlencode 'numOfRows=3'
```

| 파라미터 | 의미 | 기본값·제한 |
|---|---|---|
| itemName | 제품명 검색 | 생략 가능, 최대 200자 |
| itemSeq | 품목기준코드 | 생략 가능, 숫자 1~20자리 |
| pageNo | 페이지 | 기본 1, 범위 1~99999 |
| numOfRows | 페이지 크기 | 기본 10, 범위 1~100 |

응답은 `pageNo`, `numOfRows`, `totalCount`, `items`로 구성됩니다. 검색 결과가 없으면 `items: []`입니다. 제품 항목의 누락된 값은 null로 유지하며 없는 내용을 AI로 채우지 않습니다.

주요 제품 필드:

| 필드 | 의미 |
|---|---|
| itemSeq / itemName / entpName | 품목기준코드 / 제품명 / 업체명 |
| efcyQesitm | 효능 |
| useMethodQesitm | 사용법 |
| atpnWarnQesitm / atpnQesitm | 경고 / 주의사항 |
| intrcQesitm | 상호작용 |
| seQesitm | 부작용 |
| depositMethodQesitm | 보관법 |
| openDe / updateDe | 공개일 / 수정일 |
| itemImage | 이미지 URL |

본문은 원문 문자열이므로 HTML 태그 등이 포함될 수 있습니다. 이후 적재 단계에서 원본 보존과 검색용 텍스트 정리를 분리할 예정입니다.

## 오류

| 코드 | 의미 |
|---|---|
| INVALID_REQUEST | 조회 조건 오류 (400) |
| MFDS_NOT_CONFIGURED | 인증키 미설정 (503) |
| MFDS_AUTH_ERROR | 인증키·활용승인 오류 (503) |
| MFDS_RATE_LIMIT | 식약처 요청 한도 초과 (503) |
| MFDS_UNAVAILABLE | 연결·타임아웃·HTTP 오류 (502) |
| MFDS_API_ERROR | 식약처 업무 오류 (502) |
| MFDS_INVALID_RESPONSE | 빈 응답·형식 오류 (502) |

JSON 정상 응답 외에도 공공데이터 게이트웨이의 XML 인증·한도 오류를 처리합니다. 서비스키·원본 오류 본문은 사용자 응답에 포함하지 않습니다.

## 검증

단위·API 테스트는 가짜 식약처 응답을 사용합니다. 실제 조회 테스트는 `MEDICAL_RAG_MFDS_LIVE_TEST=true`로 실행하며 `.env`의 키로 공식 API에 1건을 요청합니다. DB와 Ollama를 사용하지 않습니다.

```bash
MEDICAL_RAG_MFDS_LIVE_TEST=true ./gradlew test --tests 'com.example.medicalrag.drug.*'
```

공식 명세: https://www.data.go.kr/data/15075057/openapi.do

이 데이터는 공급실적이 있는 일반의약품을 대상으로 하며 전체 처방약 목록은 아닙니다.
