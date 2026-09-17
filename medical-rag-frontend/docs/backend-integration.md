# Spring 백엔드 연동

## 실행

PostgreSQL과 Ollama를 실행한 상태에서 터미널 두 개를 사용합니다.

```sh
# 터미널 1
cd /Users/nagyeongahn/Desktop/medical-rag/medical-rag-backend
./gradlew bootRun
```

```sh
# 터미널 2
cd /Users/nagyeongahn/Desktop/medical-rag/medical-rag-frontend
npm run dev
```

프론트 주소는 기본 http://localhost:3000 입니다. 포트가 사용 중이면 터미널에 표시된 주소를 사용합니다.
기존 프론트 개발 서버를 실행 중이었다면 재시작합니다.

백엔드 기본 주소는 http://127.0.0.1:8080 입니다.
다른 포트를 사용하려면 프론트 폴더의 .env에 BACKEND_URL=http://127.0.0.1:포트 를 설정합니다.
서버 전용 설정이므로 VITE_ 접두사는 사용하지 않습니다.

## 연결 구조

브라우저 → /api/backend/* → Express 프록시 → Spring /api/*

개발과 빌드 실행 모두 같은 프록시를 사용하므로 별도 CORS 설정이 필요하지 않습니다.
PDF multipart는 body parser를 통과시키지 않고 원본 스트림으로 전달합니다.
Spring Bearer 토큰은 sessionStorage에 저장하고 Authorization 헤더에 붙입니다.
401 응답을 받으면 로그인 상태와 React Query 캐시를 초기화합니다.
계정은 PostgreSQL의 app_user에 저장됩니다. 기존 SQLite 계정은 자동 이전되지 않으므로 Spring에 회원가입해야 합니다.
기존 tRPC/SQLite 코드는 파일만 보존되며 실행 서버의 API에서는 사용하지 않습니다.

## 연결한 화면

| 화면 | Spring API | 동작 |
|---|---|---|
| 회원가입 | POST /api/auth/register, POST /api/auth/login | 가입 후 로그인 |
| 로그인 | POST /api/auth/login, GET /api/auth/me | 토큰 저장 및 계정 확인 |
| 계정 메뉴 | GET /api/auth/me, POST /api/auth/logout | 실제 이메일 표시, 로그아웃 |
| 문서 목록 | GET /api/documents | 본인 문서만 표시 |
| 문서 등록 | POST /api/documents | PDF 저장 |
| 업로드 후 준비 | POST /api/documents/{id}/embeddings | 자동 임베딩 |
| 문서 정보 | 문서 목록 응답 | 파일명, 등록 시각, 페이지 수, 파일 크기 |
| AI 질문 | POST /api/rag/questions | 의약품 정보 또는 의료문서 결합 질문 |
| 답변 근거 | 통합 질문 응답의 sources | 의료문서와 의약품 근거 |

등록 성공 후 임베딩이 실패해도 이미 저장한 PDF를 중복 업로드하지 않습니다.
저장된 문서는 목록에 유지하고 오류를 알립니다. 수동 임베딩 재시도 화면은 아직 없습니다.
목록 필터는 이미 불러온 파일명에 대한 브라우저 검색이며 벡터 검색이 아닙니다.

## 백엔드에는 있지만 아직 화면이 없는 기능

| 직접 구현할 기능 | Spring API | 참고 |
|---|---|---|
| 문서 삭제 버튼 | DELETE /api/documents/{id} | 본인 문서만 삭제, 성공 204 |
| 임베딩 실행·재시도 버튼 | POST /api/documents/{id}/embeddings | 업로드 후 자동 실행만 연결됨 |
| 문서 청크 검색 결과 화면 | POST /api/documents/{id}/search | body: query, topK |
| 의약품 이름 검색·선택 | GET /api/drugs?itemName=제품명 | 식약처 실시간 조회이며 저장된 DB 목록이 아님 |
| 의료문서 + 선택 의약품 결합 질문 | POST /api/rag/questions | PERSONALIZED_SAFETY 모드에서 documentId와 itemSeq 사용 |
| 충돌/정보 부족 상태 표시 | 결합 질문 응답의 evidenceStatus | 문서 단독 질문에는 이 필드가 없음 |
| 식약처 근거 카드 | 결합 질문 응답의 DRUG sources | 제품명, 항목, 원문, 업데이트 날짜, URL |
| 특정 의약품 청크 조회 | GET /api/drugs/{itemSeq}/chunks | 항목별 청크와 임베딩 메타데이터 |
| 특정 의약품 검색 | POST /api/drugs/{itemSeq}/search | body: query, topK |
| 전체 의약품 검색 | POST /api/drugs/search | body: query, topK |
| 식약처 데이터 적재 도구 | POST /api/drugs/import | pageNo, numOfRows |
| 의약품 단건 임베딩 도구 | POST /api/drugs/{itemSeq}/embeddings | 저장된 품목에 적용 |
| 의약품 배치 임베딩 도구 | POST /api/drugs/embeddings/batch | body: batchSize, 최대 100 |
| 모델 연결 확인 도구 | GET /api/ollama/test, GET /api/ollama/embedding/test | 운영 도구 후보 |

식약처 실시간 검색에서 선택한 품목도 DB 적재와 임베딩이 완료되어 있어야 RAG에서 사용할 수 있습니다.
현재 백엔드에는 관리자 역할 구분이 없으므로 위 운영 도구를 관리자 전용으로 제한한 상태는 아닙니다.

## 다음 화면: 약 선택과 결합 질문

client/src/lib/api.js에 askCombined 호출 함수를 준비했습니다.

```js
import { api } from "@/lib/api";

const result = await api.askCombined({
  documentId: selectedDocument.id,
  itemSeq: selectedDrug.itemSeq,
  question: question.trim(),
  documentTopK: 3,
  drugTopK: 7,
});
```

- CONFLICT_FOUND: 주의하거나 피해야 할 근거가 있습니다.
- NO_CONFLICT_FOUND_IN_PROVIDED_DATA: 제공 자료에서 직접 충돌하는 근거를 찾지 못했습니다. 안전하다는 판정은 아닙니다.
- INSUFFICIENT_INFORMATION: 확인에 필요한 정보가 부족합니다.
- sources의 sourceType에 따라 MEDICAL_DOCUMENT와 DRUG 카드를 구분합니다.
- 사용자가 선택한 약의 itemSeq를 전달해야 합니다. 질문에서 제품명을 임의 추측하지 않습니다.

문서 삭제, 임베딩 재시도, 청크 검색용 함수도 api.js에 준비했습니다.
다른 API는 같은 파일의 request 함수를 사용해 호출할 수 있습니다.
request에 전달하는 경로에서는 /api 접두사를 제외합니다.

## 현재 백엔드에도 없는 기능

- PDF 원본 다운로드/미리보기 API: 현재 저장한 것은 페이지 텍스트입니다.
- 진료일, 병원, 문서 종류 메타데이터 저장: 기존 입력란은 실제 저장 가능한 PDF 등록 화면으로 교체했습니다.
- 채팅 대화 이력 저장, 사용자 프로필 수정, 비밀번호 재설정.
- 저장된 의약품 DB 목록의 제품명 검색 API: 현재 GET /api/drugs는 식약처 실시간 API입니다.

## 검증 범위

- npm run check: TypeScript 검사
- npm run build: React 및 Express production 빌드
- npm test: API 요청 계약과 실제 로컬 HTTP 프록시 테스트 포함
- 프록시 테스트는 테스트용 HTTP 백엔드를 사용하며 실제 Spring/Ollama 질의 테스트를 대신하지 않습니다.
- 실제 브라우저에서는 로그인 화면과 백엔드 미실행 오류 표시를 확인했습니다.

기존 가상 테스트 문서는 owner_id가 없으면 새 계정 목록에 보이지 않습니다.
재업로드하거나 backend/docs/auth-and-document-isolation.md의 소유자 연결 SQL을 사용합니다.
