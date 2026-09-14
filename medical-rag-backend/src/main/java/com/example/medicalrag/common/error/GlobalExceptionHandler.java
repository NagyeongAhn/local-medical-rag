package com.example.medicalrag.common.error;

import com.example.medicalrag.ai.EmbeddingUnavailableException;
import com.example.medicalrag.drug.MfdsApiException;
import com.example.medicalrag.drug.embedding.DrugEmbeddingException;
import org.springframework.http.ResponseEntity;
import com.example.medicalrag.document.answer.AnswerGenerationException;
import com.example.medicalrag.document.answer.ChatUnavailableException;
import com.example.medicalrag.document.search.DocumentSearchNotReadyException;
import org.springframework.web.bind.MethodArgumentNotValidException;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import com.example.medicalrag.document.exception.DocumentNotFoundException;

import java.time.OffsetDateTime;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(com.example.medicalrag.auth.AuthException.class)
    public ResponseEntity<ApiErrorResponse> handleAuth(com.example.medicalrag.auth.AuthException exception) {
        return ResponseEntity.status(exception.status).body(new ApiErrorResponse(
                exception.code, exception.getMessage(), OffsetDateTime.now()));
    }

    @ExceptionHandler(DrugEmbeddingException.class)
    public ResponseEntity<ApiErrorResponse> handleDrugEmbedding(DrugEmbeddingException exception) {
        return ResponseEntity.status(exception.status).body(new ApiErrorResponse(
                exception.code, exception.getMessage(), OffsetDateTime.now()));
    }

    @ExceptionHandler(MfdsApiException.class)
    public ResponseEntity<ApiErrorResponse> handleMfds(MfdsApiException exception) {
        return ResponseEntity.status(exception.getStatus()).body(new ApiErrorResponse(
                exception.getCode(), exception.getMessage(), OffsetDateTime.now()));
    }

    @ExceptionHandler(ChatUnavailableException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ApiErrorResponse handleChatUnavailable(ChatUnavailableException exception) {
        return new ApiErrorResponse("CHAT_UNAVAILABLE", exception.getMessage(), OffsetDateTime.now());
    }

    @ExceptionHandler(AnswerGenerationException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    public ApiErrorResponse handleInvalidAnswer(AnswerGenerationException exception) {
        return new ApiErrorResponse("INVALID_AI_RESPONSE", exception.getMessage(), OffsetDateTime.now());
    }

    @ExceptionHandler(DocumentSearchNotReadyException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiErrorResponse handleSearchNotReady(DocumentSearchNotReadyException exception) {
        return new ApiErrorResponse("DOCUMENT_NOT_INDEXED", exception.getMessage(), OffsetDateTime.now());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiErrorResponse handleValidation(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .distinct().sorted().collect(Collectors.joining(" "));
        return new ApiErrorResponse("INVALID_REQUEST", message,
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
