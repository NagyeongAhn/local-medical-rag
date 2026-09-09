package com.example.medicalrag.document.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

// 페이지 경계를 유지하며 문자 단위로 분할
@Service
public class TextChunkService {

    private static final int CHUNK_SIZE = 1000;
    private static final int CHUNK_OVERLAP = 200;

    public List<String> split(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }

        String normalizedText = text.strip();
        // 보조 유니코드 문자(이모지 등)가 중간에서 잘리지 않도록 코드 포인트를 사용합니다.
        int[] characters = normalizedText.codePoints().toArray();
        List<String> chunks = new ArrayList<>();
        int start = 0;

        while (start < characters.length) {
            int end = Math.min(start + CHUNK_SIZE, characters.length);
            String chunk = new String(characters, start, end - start).strip();
            if (!chunk.isBlank()) {
                chunks.add(chunk);
            }
            if (end == characters.length) {
                break;
            }
            start = end - CHUNK_OVERLAP;
        }
        return chunks;
    }
}
