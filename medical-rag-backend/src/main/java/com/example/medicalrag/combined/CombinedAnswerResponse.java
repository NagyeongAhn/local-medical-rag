package com.example.medicalrag.combined;

import java.util.List;
import java.util.UUID;

public record CombinedAnswerResponse(
        UUID documentId,
        String itemSeq,
        String question,
        MedicationEvidenceStatus evidenceStatus,
        String answer,
        List<CombinedAnswerSource> sources
) {}
