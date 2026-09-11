package com.example.medicalrag.drug.search;

import com.example.medicalrag.common.error.GlobalExceptionHandler;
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

class GlobalDrugSearchControllerTest {
    private final DrugSearchService service = mock(DrugSearchService.class);
    private final org.springframework.test.web.servlet.MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new GlobalDrugSearchController(service))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
    private final String url = "/api/drugs/search";

    @Test
    void searchesAcrossDrugs() throws Exception {
        when(service.searchAll(any())).thenReturn(List.of(new DrugChunkSearchResponse(
                1, "198601285", "가상제품", "업체", "EFFICACY", "효능", 0,
                "효능 내용", 0.91, "출처", null, 1)));

        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"소화불량 의약품\",\"topK\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].itemSeq").value("198601285"))
                .andExpect(jsonPath("$[0].sectionLabel").value("효능"));
    }

    @Test
    void rejectsInvalidRequestAndReportsIncompleteCorpus() throws Exception {
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        when(service.searchAll(any())).thenThrow(new DrugEmbeddingException(
                HttpStatus.CONFLICT, "DRUG_CORPUS_NOT_READY", "남은 품목: 1"));
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"질문\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DRUG_CORPUS_NOT_READY"));
    }
}
