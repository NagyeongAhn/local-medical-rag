package com.example.medicalrag.document.service;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class TextChunkServiceTest {
    private final TextChunkService service = new TextChunkService();

    @Test
    void blankTextProducesNoChunks() {
        assertTrue(service.split(null).isEmpty());
        assertTrue(service.split(" \n\t ").isEmpty());
    }

    @Test
    void shortTextIsTrimmed() {
        assertEquals(List.of("검사 결과"), service.split("  검사 결과  "));
    }

    @Test
    void exactSizeProducesOneChunk() {
        String text = "가".repeat(1000);
        assertEquals(List.of(text), service.split(text));
    }

    @Test
    void longTextPreservesOverlapAndLastPart() {
        String text = "가".repeat(800) + "나".repeat(200)
                + "다".repeat(600) + "라".repeat(200) + "마".repeat(700);
        assertEquals(List.of(text.substring(0, 1000), text.substring(800, 1800),
                text.substring(1600)), service.split(text));
    }

    @Test
    void oneCharacterPastBoundaryIsPreserved() {
        String text = "가".repeat(1000) + "끝";
        assertEquals(List.of(text.substring(0, 1000), text.substring(800)),
                service.split(text));
    }

    @Test
    void unicodeCharactersAreNotSplitInHalf() {
        String text = "😀".repeat(1001);
        assertEquals(List.of("😀".repeat(1000), "😀".repeat(201)), service.split(text));
    }
}
