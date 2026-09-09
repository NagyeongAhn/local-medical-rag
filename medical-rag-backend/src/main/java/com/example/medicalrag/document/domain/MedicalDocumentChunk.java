package com.example.medicalrag.document.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 검색에 사용할 페이지별 텍스트 청크
@Getter
@Entity
@Table(
        name = "medical_document_chunk",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_medical_document_chunk",
                        columnNames = {"document_id", "chunk_index"}
                )
        }
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MedicalDocumentChunk {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    private MedicalDocument document;

    @Column(name = "page_number", nullable = false)
    private int pageNumber;

    @Column(name = "chunk_index", nullable = false)
    private int chunkIndex;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Builder
    public MedicalDocumentChunk(
            MedicalDocument document,
            int pageNumber,
            int chunkIndex,
            String content
    ) {
        this.document = document;
        this.pageNumber = pageNumber;
        this.chunkIndex = chunkIndex;
        this.content = content;
    }
}
