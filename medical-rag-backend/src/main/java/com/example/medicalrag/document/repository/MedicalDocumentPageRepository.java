package com.example.medicalrag.document.repository;

import com.example.medicalrag.document.domain.MedicalDocumentPage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

// 특정 문서의 페이지를 페이지 번호순으로 조회
public interface MedicalDocumentPageRepository
        extends JpaRepository<MedicalDocumentPage, Long> {

    List<MedicalDocumentPage>
    findAllByDocument_IdOrderByPageNumberAsc(UUID documentId);
}