# 사용자 인증과 의료문서 격리

## 구조

- `app_user`: UUID, 정규화된 이메일, BCrypt 비밀번호 해시, 가입 시각
- `auth_token`: SHA-256 토큰 해시, 사용자 UUID, 만료 시각
- `medical_document.owner_id`: 업로드한 사용자 UUID
- Bearer 토큰 유효 기간은 12시간입니다. 만료 시 다시 로그인합니다.
- 쿠키 세션을 사용하지 않습니다. 로그인 토큰을 URL이나 요청 본문에 넣지 않습니다.
- 회원가입과 로그인, health를 제외한 모든 API에는 인증이 필요합니다.
- 의약품 데이터는 로그인한 사용자들이 공용으로 이용합니다.

## Postman

백엔드를 재시작하면 Flyway V7이 테이블과 문서 소유자 컬럼을 생성합니다.

### 1. 회원가입

`POST http://localhost:8080/api/auth/register`

Body → raw → JSON:

```json
{
  "email": "user@example.com",
  "password": "my-password-123"
}
```

성공: 201, `id`와 `email` 반환. 중복 이메일: 409.
비밀번호는 8자 이상, UTF-8 기준 72바이트 이하입니다.

### 2. 로그인

`POST http://localhost:8080/api/auth/login`

동일한 JSON을 전송합니다. 성공하면 `accessToken`, `tokenType`, `expiresAt`을 반환합니다.
비밀번호 오류: 401.

### 3. 인증 API 호출

Postman Authorization → Type: Bearer Token → Token에 `accessToken` 값만 붙여넣습니다.

- `GET /api/auth/me`: 현재 계정 조회
- `POST /api/auth/logout`: 현재 토큰 삭제, 204 반환
- `POST /api/documents`: multipart의 `file`로 PDF 업로드, 로그인 사용자에게 귀속
- `GET /api/documents`: 본인 문서 목록
- `DELETE /api/documents/{id}`: 본인 문서 삭제
- `POST /api/documents/{id}/embeddings`: 본인 문서 임베딩
- `POST /api/documents/{id}/search`: 본인 문서 검색
- `POST /api/documents/{id}/questions`: 본인 문서 질문
- `POST /api/rag/questions`: 요청의 `documentId`가 본인 문서일 때만 실행

인증 없음/토큰 만료/로그아웃한 토큰: 401.
다른 사용자 문서 또는 없는 문서: 동일하게 404.
클라이언트가 `ownerId`를 보내도 소유자 설정에 사용하지 않습니다.

### 4. 두 계정 격리 확인

1. A와 B 계정을 각각 가입하고 로그인합니다.
2. A 토큰으로 PDF를 업로드하고 반환된 문서 ID를 기록합니다.
3. A 토큰으로 목록을 조회하면 해당 문서가 보입니다.
4. B 토큰으로 목록을 조회하면 A 문서는 보이지 않습니다.
5. B 토큰으로 A 문서의 삭제, 임베딩, 검색, 질문, 결합 RAG를 요청하면 모두 404입니다.
6. A 토큰으로 로그아웃한 뒤 같은 토큰으로 목록을 요청하면 401입니다.

## 기존 문서

기존 문서는 삭제하지 않습니다. 다만 `owner_id`가 NULL이므로 누구에게도 표시하지 않습니다.
새로 업로드하는 방법이 가장 간단합니다.

기존 가상 테스트 문서를 본인 계정에 유지하려면 관리자가 DB 콘솔에서 사용자 ID와 문서 ID를 확인한 뒤
아래 SQL의 자리표시자를 실제 UUID로 바꿔 실행할 수 있습니다. 공개 API로 소유자를 변경할 수는 없습니다.

```sql
SELECT id, email FROM app_user;
SELECT id, original_filename, owner_id FROM medical_document;

UPDATE medical_document
SET owner_id = '<사용자 UUID>'::uuid
WHERE id = '<문서 UUID>'::uuid
  AND owner_id IS NULL;
```

## 검증

인증 필터 테스트는 실제 Spring Security 필터 체인을 사용합니다.
DB 없는 테스트에서 비밀번호 해시, 토큰 해시 저장, 인증 실패, 로그아웃,
소유자별 목록·삭제·청크 조회 제한을 확인합니다.

PostgreSQL 통합 테스트는 `MEDICAL_RAG_TEST_DB_URL`, `MEDICAL_RAG_TEST_DB_USER`,
`MEDICAL_RAG_TEST_DB_PASSWORD`를 설정할 때만 실행됩니다.
임시 스키마에서 마이그레이션과 다른 사용자의 임베딩 조회·검색·갱신 거절을 확인합니다.
