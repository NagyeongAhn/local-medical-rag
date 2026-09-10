package com.example.medicalrag.drug.search;

public record DrugChunkSearchResponse(
        long chunkId, String itemSeq, String itemName, String entpName,
        String section, String sectionLabel, int chunkIndex, String content,
        double similarity, String sourceUrl, String sourceUpdateDate, long contentVersion
) {}
