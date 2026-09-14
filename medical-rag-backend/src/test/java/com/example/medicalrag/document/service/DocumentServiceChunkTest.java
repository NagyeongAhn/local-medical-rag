package com.example.medicalrag.document.service;

import com.example.medicalrag.document.domain.MedicalDocument;
import com.example.medicalrag.document.domain.MedicalDocumentChunk;
import com.example.medicalrag.document.repository.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DocumentServiceChunkTest {
    @org.junit.jupiter.api.BeforeEach
    void authenticate() {
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        java.util.UUID.randomUUID(), null, List.of()));
    }
    @org.junit.jupiter.api.AfterEach
    void clearAuthentication() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }
    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void uploadStoresChunksWithSourcePagesAndContinuousIndexes() throws Exception {
        var documents = mock(MedicalDocumentRepository.class);
        var pages = mock(MedicalDocumentPageRepository.class);
        var chunks = mock(MedicalDocumentChunkRepository.class);
        when(documents.save(any(MedicalDocument.class))).thenAnswer(call -> call.getArgument(0));
        var service = new DocumentService(documents, pages, chunks, new TextChunkService());

        byte[] bytes;
        try (var pdf = new PDDocument(); var output = new ByteArrayOutputStream()) {
            for (String text : List.of("A".repeat(1100), "", "Final page")) {
                var page = new PDPage();
                pdf.addPage(page);
                try (var stream = new PDPageContentStream(pdf, page)) {
                    stream.beginText();
                    stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 1);
                    stream.newLineAtOffset(10, 700);
                    stream.showText(text);
                    stream.endText();
                }
            }
            pdf.save(output);
            bytes = output.toByteArray();
        }

        var document = service.upload(new MockMultipartFile(
                "file", "test.pdf", "application/pdf", bytes));
        ArgumentCaptor<List<MedicalDocumentChunk>> captor = ArgumentCaptor.forClass(List.class);
        verify(chunks).saveAll(captor.capture());
        var saved = captor.getValue();
        assertEquals(3, saved.size());
        assertEquals(List.of(1, 1, 3), saved.stream().map(MedicalDocumentChunk::getPageNumber).toList());
        assertEquals(List.of(0, 1, 2), saved.stream().map(MedicalDocumentChunk::getChunkIndex).toList());
        assertEquals(List.of("A".repeat(1000), "A".repeat(300), "Final page"),
                saved.stream().map(MedicalDocumentChunk::getContent).toList());
        assertTrue(saved.stream().allMatch(chunk -> chunk.getDocument() == document));
        assertEquals(com.example.medicalrag.auth.CurrentUser.id(), document.getOwnerId());
        verify(pages).saveAll(any());
    }
}
