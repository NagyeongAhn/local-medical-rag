package com.example.medicalrag.document.exception;

import java.util.UUID;

public class DocumentNotFoundException extends RuntimeException {

    public DocumentNotFoundException(UUID documentId) {
        super("문서를 찾을 수 없습니다. 문서 ID: " + documentId);
    }
}