package com.example.medicalrag.document.repository;

import com.example.medicalrag.document.domain.MedicalDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

// 문서 목록을 최신 업로드 순으로 조회
public interface MedicalDocumentRepository
        extends JpaRepository<MedicalDocument, UUID> {

    List<MedicalDocument> findAllByOwnerIdOrderByCreatedAtDesc(UUID ownerId);
    java.util.Optional<MedicalDocument> findByIdAndOwnerId(UUID id, UUID ownerId);
}
