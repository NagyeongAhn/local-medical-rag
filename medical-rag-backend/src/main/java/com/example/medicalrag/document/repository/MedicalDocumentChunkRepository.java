package com.example.medicalrag.document.repository;

import com.example.medicalrag.document.domain.MedicalDocumentChunk;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MedicalDocumentChunkRepository
        extends JpaRepository<MedicalDocumentChunk, Long> {

    List<MedicalDocumentChunk> findAllByDocument_IdOrderByChunkIndexAsc(UUID documentId);
}
