package com.example.medicalrag.ai;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/ollama")
public class OllamaConnectionController {

    private final ChatModel chatModel;

    public OllamaConnectionController(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @GetMapping("/test")
    public Map<String, String> test() {
        String response = chatModel.call(
                "연결 확인 테스트입니다. 'Ollama 연결 성공'이라고만 답하세요."
        );

        return Map.of(
                "status", "UP",
                "model", "qwen3:14b",
                "response", response
        );
    }
}