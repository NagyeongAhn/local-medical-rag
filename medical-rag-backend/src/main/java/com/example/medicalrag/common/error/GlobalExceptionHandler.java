package com.example.medicalrag.common.error;

import com.example.medicalrag.ai.EmbeddingUnavailableException;
import com.example.medicalrag.document.search.DocumentSearchNotReadyException;
import org.springframework.web.bind.MethodArgumentNotValidException;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import com.example.medicalrag.document.exception.DocumentNotFoundException;

import java.time.OffsetDateTime;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(DocumentSearchNotReadyException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiErrorResponse handleSearchNotReady(DocumentSearchNotReadyException exception) {
        return new ApiErrorResponse("DOCUMENT_NOT_INDEXED", exception.getMessage(), OffsetDateTime.now());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiErrorResponse handleValidation(MethodArgumentNotValidException exception) {
        return new ApiErrorResponse("INVALID_REQUEST", "질문은 1~1000자, topK는 1~20으로 입력해 주세요.",
                OffsetDateTime.now());
    }

    @ExceptionHandler(EmbeddingUnavailableException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ApiErrorResponse handleEmbeddingUnavailable(EmbeddingUnavailableException exception) {
        return new ApiErrorResponse(
                "EMBEDDING_UNAVAILABLE",
                exception.getMessage(),
                OffsetDateTime.now()
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiErrorResponse handleIllegalArgument(
            IllegalArgumentException exception
    ) {
        return new ApiErrorResponse(
                "INVALID_DOCUMENT",
                exception.getMessage(),
                OffsetDateTime.now()
        );
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    public ApiErrorResponse handleFileSizeExceeded(
            MaxUploadSizeExceededException exception
    ) {
        return new ApiErrorResponse(
                "FILE_SIZE_EXCEEDED",
                "PDF 파일은 10MB를 초과할 수 없습니다.",
                OffsetDateTime.now()
        );
    }

    @ExceptionHandler(DocumentNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiErrorResponse handleDocumentNotFound(
            DocumentNotFoundException exception
    ) {
        return new ApiErrorResponse(
                "DOCUMENT_NOT_FOUND",
                exception.getMessage(),
                OffsetDateTime.now()
        );
    }
}
