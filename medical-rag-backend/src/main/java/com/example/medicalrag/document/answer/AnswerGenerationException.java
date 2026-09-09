package com.example.medicalrag.document.answer;

public class AnswerGenerationException extends RuntimeException {
    public AnswerGenerationException() {
        super("AI 답변 또는 출처 형식이 올바르지 않습니다. 다시 요청해 주세요.");
    }
}
