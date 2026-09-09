package com.example.medicalrag.document.answer;

public class ChatUnavailableException extends RuntimeException {
    public ChatUnavailableException(Throwable cause) {
        super("답변을 생성할 수 없습니다. Ollama 실행 상태와 채팅 모델 설치를 확인해 주세요.", cause);
    }
}
