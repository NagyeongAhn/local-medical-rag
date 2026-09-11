package com.example.medicalrag.drug.answer;

import com.example.medicalrag.common.error.GlobalExceptionHandler;
import com.example.medicalrag.document.answer.AnswerGenerationException;
import com.example.medicalrag.drug.embedding.DrugEmbeddingException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GlobalDrugQuestionControllerTest {
    private final GlobalDrugAnswerService service = mock(GlobalDrugAnswerService.class);
    private final org.springframework.test.web.servlet.MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new GlobalDrugQuestionController(service))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
    private final String url = "/api/drugs/questions";

    @Test
    void returnsAnswerWithProductSource() throws Exception {
        when(service.answer(any())).thenReturn(new GlobalDrugAnswerResponse("소화불량 의약품은?",
                "첫 번째 제품입니다. [S1]", List.of(new DrugAnswerSource("S1", 1, "198601285",
                "첫 번째 제품", "업체", "EFFICACY", "효능", 0, "원문", 0.9,
                "출처", null, 1))));

        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"소화불량 의약품은?\",\"topK\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("첫 번째 제품입니다. [S1]"))
                .andExpect(jsonPath("$.sources[0].itemSeq").value("198601285"))
                .andExpect(jsonPath("$.sources[0].sectionLabel").value("효능"));
    }

    @Test
    void validatesRequestAndMapsCorpusOrModelErrors() throws Exception {
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        doThrow(new DrugEmbeddingException(
                HttpStatus.CONFLICT, "DRUG_CORPUS_NOT_READY", "남은 품목: 1"))
                .when(service).answer(any());
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"질문\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DRUG_CORPUS_NOT_READY"));

        doThrow(new AnswerGenerationException()).when(service).answer(any());
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"질문\"}"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("INVALID_AI_RESPONSE"));
    }
}
