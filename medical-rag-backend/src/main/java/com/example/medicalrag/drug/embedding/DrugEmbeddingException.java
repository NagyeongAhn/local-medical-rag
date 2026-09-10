package com.example.medicalrag.drug.embedding;

import org.springframework.http.HttpStatus;

public class DrugEmbeddingException extends RuntimeException {
    public final HttpStatus status;
    public final String code;
    public DrugEmbeddingException(HttpStatus status, String code, String message) {
        super(message); this.status = status; this.code = code;
    }
}
