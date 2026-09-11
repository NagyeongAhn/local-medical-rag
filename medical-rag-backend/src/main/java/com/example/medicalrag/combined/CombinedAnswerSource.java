package com.example.medicalrag.combined;

public sealed interface CombinedAnswerSource
        permits CombinedDocumentSource, CombinedDrugSource {
    String sourceId();
    CombinedSourceType sourceType();
    long chunkId();
    String content();
    double similarity();
}
