package com.example.medicalrag.drug.answer;

import com.example.medicalrag.drug.search.DrugChunkSearchResponse;

// 출처는 모델이 생성하지 않고 검색된 DB 원문과 메타데이터로 구성합니다.
public record DrugAnswerSource(
        String sourceId, long chunkId, String itemSeq, String itemName, String entpName,
        String section, String sectionLabel, int chunkIndex, String content,
        double similarity, String sourceUrl, String sourceUpdateDate, long contentVersion
) {
    public static DrugAnswerSource from(String sourceId, DrugChunkSearchResponse chunk) {
        return new DrugAnswerSource(sourceId, chunk.chunkId(), chunk.itemSeq(), chunk.itemName(),
                chunk.entpName(), chunk.section(), chunk.sectionLabel(), chunk.chunkIndex(),
                chunk.content(), chunk.similarity(), chunk.sourceUrl(), chunk.sourceUpdateDate(),
                chunk.contentVersion());
    }
}
