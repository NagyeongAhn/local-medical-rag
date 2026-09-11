package com.example.medicalrag.combined;

import com.example.medicalrag.drug.search.DrugChunkSearchResponse;

public record CombinedDrugSource(
        String sourceId,
        CombinedSourceType sourceType,
        long chunkId,
        String itemSeq,
        String itemName,
        String entpName,
        String section,
        String sectionLabel,
        int chunkIndex,
        String content,
        double similarity,
        String sourceUrl,
        String sourceUpdateDate,
        long contentVersion
) implements CombinedAnswerSource {
    public static CombinedDrugSource from(String sourceId, DrugChunkSearchResponse chunk) {
        return new CombinedDrugSource(sourceId, CombinedSourceType.DRUG, chunk.chunkId(),
                chunk.itemSeq(), chunk.itemName(), chunk.entpName(), chunk.section(),
                chunk.sectionLabel(), chunk.chunkIndex(), chunk.content(), chunk.similarity(),
                chunk.sourceUrl(), chunk.sourceUpdateDate(), chunk.contentVersion());
    }
}
