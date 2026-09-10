# 로컬 인증키 설정

`medical-rag-backend/.env`에 공공데이터포털의 Decoding 인증키를 입력합니다.

```dotenv
MFDS_SERVICE_KEY=발급받은_Decoding_인증키
```

- 따옴표나 `export`를 붙이지 않습니다. Spring이 이 파일을 Java properties 형식으로 읽습니다.
- `.env`는 기존 `.gitignore` 설정으로 Git에서 제외됩니다. `.env.example`만 공유합니다.
- 다른 PC에서는 `.env.example`을 `.env`로 복사하고 인증키를 입력하세요.
- 파일 변경 후 백엔드를 재시작하세요. IntelliJ 실행 작업 디렉터리는 프로젝트 루트 또는 `medical-rag-backend`로 설정합니다.
- 그 외 작업 디렉터리에서는 `SPRING_CONFIG_IMPORT` 환경변수에 `optional:file:/절대경로/.env[.properties]`를 지정할 수 있습니다.

`application.properties`가 `.env`를 읽고 `MFDS_SERVICE_KEY`를 `mfds.service-key` 설정으로 연결합니다. 이후 식약처 API 클라이언트에서 이 설정을 사용하면 됩니다.

이 파일을 읽는 것은 Spring 설정을 추가하는 것이며 터미널이나 OS의 환경변수를 변경하는 것은 아닙니다. `.env`가 없어도 기존 문서 기능을 실행할 수 있습니다. API 호출·의약품 적재 기능은 별도로 구현해야 합니다.
