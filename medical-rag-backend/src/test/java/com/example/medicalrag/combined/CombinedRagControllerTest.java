package com.example.medicalrag.combined;

import com.example.medicalrag.common.error.GlobalExceptionHandler;
import com.example.medicalrag.document.answer.AnswerGenerationException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CombinedRagControllerTest {
    private final CombinedRagService service = mock(CombinedRagService.class);
    private final org.springframework.test.web.servlet.MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new CombinedRagController(service)).setControllerAdvice(new GlobalExceptionHandler()).build();
    private final UUID documentId = UUID.randomUUID();
    private final String url = "/api/rag/questions";

    @Test
    void returnsStatusAndTwoSourceTypes() throws Exception {
        when(service.answer(any())).thenReturn(new CombinedAnswerResponse(documentId, "198601285", "먹어도 되나요?",
                MedicationEvidenceStatus.CONFLICT_FOUND, "충돌 근거가 있습니다. [M1][D1]",
                List.of(new CombinedDocumentSource("M1", CombinedSourceType.MEDICAL_DOCUMENT,
                                1, documentId, "문서.pdf", 2, 0, "문서 원문", 0.8),
                        new CombinedDrugSource("D1", CombinedSourceType.DRUG, 2, "198601285",
                                "파메콘정", "업체", "PRECAUTIONS", "주의사항", 0, "의약품 원문",
                                0.9, "출처", null, 1))));
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.itemSeq").value("198601285"))
                .andExpect(jsonPath("$.evidenceStatus").value("CONFLICT_FOUND"))
                .andExpect(jsonPath("$.sources[0].sourceType").value("MEDICAL_DOCUMENT"))
                .andExpect(jsonPath("$.sources[1].sourceType").value("DRUG"));
    }

    @Test
    void rejectsMissingDrugAndOutOfRangeFields() throws Exception {
        for (String body : List.of("{}",
                "{\"documentId\":\"" + documentId + "\",\"question\":\"질문\"}",
                "{\"documentId\":\"" + documentId + "\",\"itemSeq\":\" \",\"question\":\"질문\"}",
                "{\"documentId\":\"" + documentId + "\",\"itemSeq\":\"198601285\",\"question\":\"질문\",\"drugTopK\":11}")) {
            mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void invalidModelAnswerIsMapped() throws Exception {
        when(service.answer(any())).thenThrow(new AnswerGenerationException());
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isBadGateway()).andExpect(jsonPath("$.code").value("INVALID_AI_RESPONSE"));
    }

    private String validBody() {
        return "{\"documentId\":\"" + documentId
                + "\",\"itemSeq\":\"198601285\",\"question\":\"먹어도 되나요?\"}";
    }
}
