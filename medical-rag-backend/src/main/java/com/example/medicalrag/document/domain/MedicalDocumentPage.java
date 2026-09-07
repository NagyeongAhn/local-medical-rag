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

// 의료 문서 페이지
@Getter
@Entity
@Table(
        name = "medical_document_page",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_medical_document_page",
                        columnNames = {"document_id", "page_number"}
                )
        }
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MedicalDocumentPage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    private MedicalDocument document;

    @Column(name = "page_number", nullable = false)
    private int pageNumber;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Builder
    public MedicalDocumentPage(
            MedicalDocument document,
            int pageNumber,
            String content
    ) {
        this.document = document;
        this.pageNumber = pageNumber;
        this.content = content;
    }
}