package com.example.medicalrag.document.dto;

import com.example.medicalrag.document.domain.MedicalDocument;
import lombok.Builder;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Builder
public class DocumentUploadResponse {

    private final UUID id;
    private final String originalFilename;
    private final long fileSize;
    private final int pageCount;
    private final OffsetDateTime createdAt;

    public static DocumentUploadResponse from(MedicalDocument document) {
        return DocumentUploadResponse.builder()
                .id(document.getId())
                .originalFilename(document.getOriginalFilename())
                .fileSize(document.getFileSize())
                .pageCount(document.getPageCount())
                .createdAt(document.getCreatedAt())
                .build();
    }
}