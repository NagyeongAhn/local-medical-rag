package com.example.medicalrag.document.service;

import com.example.medicalrag.document.domain.MedicalDocument;
import com.example.medicalrag.document.domain.MedicalDocumentChunk;
import com.example.medicalrag.document.repository.MedicalDocumentChunkRepository;
import com.example.medicalrag.document.domain.MedicalDocumentPage;
import com.example.medicalrag.document.repository.MedicalDocumentPageRepository;
import com.example.medicalrag.document.repository.MedicalDocumentRepository;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.example.medicalrag.document.exception.DocumentNotFoundException;

import java.util.UUID;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// PDF를 읽고 페이지별 텍스트를 PostgreSQL에 저장
/*PDF 파일 검사
→ PDFBox로 파일 열기
→ 암호화 및 페이지 검사
→ 페이지별 텍스트 추출
→ 스캔 PDF 여부 확인
→ medical_document 저장
→ medical_document_page 일괄 저장
→ 페이지별 청크 분할 및 저장*/
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentService {

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024;

    private final MedicalDocumentRepository documentRepository;
    private final MedicalDocumentPageRepository pageRepository;
    private final MedicalDocumentChunkRepository chunkRepository;
    private final TextChunkService textChunkService;

    @Transactional
    public MedicalDocument upload(MultipartFile file) {
        UUID ownerId = com.example.medicalrag.auth.CurrentUser.id();
        validateFile(file);

        String filename = StringUtils.cleanPath(file.getOriginalFilename());

        try {
            byte[] pdfBytes = file.getBytes();

            try (PDDocument pdfDocument = Loader.loadPDF(pdfBytes)) {
                validatePdf(pdfDocument);

                int pageCount = pdfDocument.getNumberOfPages();
                List<String> extractedPages = extractPages(pdfDocument);

                boolean hasText = extractedPages.stream()
                        .anyMatch(text -> !text.isBlank());

                if (!hasText) {
                    throw new IllegalArgumentException(
                            "PDF에서 텍스트를 추출할 수 없습니다. 스캔 PDF는 현재 지원하지 않습니다."
                    );
                }

                MedicalDocument document = MedicalDocument.builder()
                        .ownerId(ownerId)
                        .originalFilename(filename)
                        .contentType("application/pdf")
                        .fileSize(file.getSize())
                        .pageCount(pageCount)
                        .build();

                MedicalDocument savedDocument =
                        documentRepository.save(document);

                List<MedicalDocumentPage> pages = new ArrayList<>();

                for (int index = 0; index < extractedPages.size(); index++) {
                    MedicalDocumentPage page =
                            MedicalDocumentPage.builder()
                                    .document(savedDocument)
                                    .pageNumber(index + 1)
                                    .content(extractedPages.get(index))
                                    .build();

                    pages.add(page);
                }

                pageRepository.saveAll(pages);
                saveChunks(savedDocument, extractedPages);

                return savedDocument;
            }
        } catch (IOException exception) {
            throw new IllegalArgumentException(
                    "PDF 파일을 읽는 중 오류가 발생했습니다.",
                    exception
            );
        }
    }

    private void saveChunks(MedicalDocument document, List<String> extractedPages) {
        List<MedicalDocumentChunk> chunks = new ArrayList<>();
        int chunkIndex = 0;

        for (int pageIndex = 0; pageIndex < extractedPages.size(); pageIndex++) {
            for (String content : textChunkService.split(extractedPages.get(pageIndex))) {
                chunks.add(MedicalDocumentChunk.builder()
                        .document(document)
                        .pageNumber(pageIndex + 1)
                        .chunkIndex(chunkIndex++)
                        .content(content)
                        .build());
            }
        }
        chunkRepository.saveAll(chunks);
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("PDF 파일이 필요합니다.");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "PDF 파일은 10MB를 초과할 수 없습니다."
            );
        }

        String filename = file.getOriginalFilename();

        if (!StringUtils.hasText(filename)) {
            throw new IllegalArgumentException("파일명이 없습니다.");
        }

        String cleanedFilename = StringUtils.cleanPath(filename);

        if (cleanedFilename.contains("..")) {
            throw new IllegalArgumentException("올바르지 않은 파일명입니다.");
        }

        if (!cleanedFilename.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            throw new IllegalArgumentException("PDF 파일만 업로드할 수 있습니다.");
        }
    }

    private void validatePdf(PDDocument pdfDocument) {
        if (pdfDocument.isEncrypted()) {
            throw new IllegalArgumentException(
                    "암호화된 PDF는 현재 지원하지 않습니다."
            );
        }

        if (pdfDocument.getNumberOfPages() == 0) {
            throw new IllegalArgumentException(
                    "페이지가 없는 PDF입니다."
            );
        }
    }

    private List<String> extractPages(PDDocument pdfDocument)
            throws IOException {

        List<String> pages = new ArrayList<>();

        for (int pageNumber = 1;
             pageNumber <= pdfDocument.getNumberOfPages();
             pageNumber++) {

            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setStartPage(pageNumber);
            stripper.setEndPage(pageNumber);

            String text = stripper.getText(pdfDocument).trim();
            pages.add(text);
        }

        return pages;
    }

    public List<MedicalDocument> findAll() {
        return documentRepository.findAllByOwnerIdOrderByCreatedAtDesc(com.example.medicalrag.auth.CurrentUser.id());
    }

    // 문서 삭제
    @Transactional
    public void delete(UUID documentId) {
        MedicalDocument document = documentRepository.findByIdAndOwnerId(documentId, com.example.medicalrag.auth.CurrentUser.id())
                .orElseThrow(() -> new DocumentNotFoundException(documentId));

        documentRepository.delete(document);
    }
}
