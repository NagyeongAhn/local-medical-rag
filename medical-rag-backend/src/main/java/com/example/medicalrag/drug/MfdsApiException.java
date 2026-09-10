package com.example.medicalrag.drug;

import org.springframework.http.HttpStatus;

public class MfdsApiException extends RuntimeException {
    private final HttpStatus status;
    private final String code;

    // 원본 예외에는 인증키가 포함된 URL이 있을 수 있으므로 전달하거나 출력하지 않습니다.
    public MfdsApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }
}
