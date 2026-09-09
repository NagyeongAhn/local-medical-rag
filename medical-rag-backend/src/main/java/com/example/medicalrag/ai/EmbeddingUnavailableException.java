package com.example.medicalrag.ai;

public class EmbeddingUnavailableException extends RuntimeException {

    private static final String MESSAGE =
            "임베딩을 생성할 수 없습니다. Ollama 실행 상태와 임베딩 모델 설치를 확인해 주세요.";

    public EmbeddingUnavailableException() {
        super(MESSAGE);
    }

    public EmbeddingUnavailableException(Throwable cause) {
        super(MESSAGE, cause);
    }
}
