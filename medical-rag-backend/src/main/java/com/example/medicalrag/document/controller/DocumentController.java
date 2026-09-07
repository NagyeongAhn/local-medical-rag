package com.example.medicalrag.document.controller;

import com.example.medicalrag.document.domain.MedicalDocument;
import com.example.medicalrag.document.dto.DocumentListResponse;
import com.example.medicalrag.document.dto.DocumentUploadResponse;
import com.example.medicalrag.document.service.DocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;


@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;

    //문서 업로드
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentUploadResponse upload(
            @RequestPart("file") MultipartFile file
    ) {
        MedicalDocument document = documentService.upload(file);
        return DocumentUploadResponse.from(document);
    }

    //문서 목록
    @GetMapping
    public List<DocumentListResponse> findAll() {
        return documentService.findAll().stream()
                .map(DocumentListResponse::from)
                .toList();
    }

    //문서 삭제
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") UUID documentId) {
        documentService.delete(documentId);
    }
}