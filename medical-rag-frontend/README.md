# Medical RAG Frontend

React + Vite 화면을 Spring 백엔드와 연결했습니다.
Express 서버는 화면 제공과 /api/backend 경로의 백엔드 요청 전달을 담당합니다.

```sh
cd medical-rag-frontend
npm install
npm run dev
```

백엔드도 http://127.0.0.1:8080 에 실행해야 합니다.
기본 프론트 주소는 http://localhost:3000 입니다. 사용 중인 포트라면 터미널에 표시된 주소를 사용합니다.
다른 백엔드 주소는 서버 전용 BACKEND_URL 환경변수로 설정합니다.

- npm run check: TypeScript 검사
- npm run build: React와 Express 빌드
- npm start: 빌드한 서버 실행
- npm test: API 및 프록시 테스트

회원가입과 로그인은 Spring의 app_user 계정을 사용합니다.
기존 SQLite 계정은 이전되지 않습니다. Spring에 새로 회원가입하세요.
문서 목록, 업로드 후 자동 임베딩, 문서 질문과 원문 출처를 실제 API에 연결했습니다.

연결 구조, 실행 방법, 직접 구현할 화면과 API는 [백엔드 연동 안내](docs/backend-integration.md)를 참고하세요.
