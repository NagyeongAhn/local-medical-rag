package com.example.medicalrag.document.answer;

import com.example.medicalrag.document.search.ChunkSearchResponse;
import java.util.UUID;

// 출처 메타데이터와 원문은 모델 출력이 아닌 DB 검색 결과에서 가져옵니다.
public record AnswerSource(String sourceId, long chunkId, UUID documentId,
                           String originalFilename, int pageNumber, int chunkIndex,
                           String content, double similarity) {
    public static AnswerSource from(String sourceId, ChunkSearchResponse chunk) {
        return new AnswerSource(sourceId, chunk.chunkId(), chunk.documentId(), chunk.originalFilename(),
                chunk.pageNumber(), chunk.chunkIndex(), chunk.content(), chunk.similarity());
    }
}
