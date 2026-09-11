package com.example.medicalrag.drug.search;

import com.example.medicalrag.ai.*;
import com.example.medicalrag.drug.embedding.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import java.util.Arrays;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DrugSearchServiceTest {
    private final DrugVectorRepository repository = mock(DrugVectorRepository.class);
    private final EmbeddingService embeddings = mock(EmbeddingService.class);
    private final DrugSearchService service = new DrugSearchService(repository, embeddings, "bge-m3");

    @Test
    void embedsQuestionAndSearchesSelectedDrugWithDefaultLimit() {
        float[] vector = new float[1024]; vector[0] = 1;
        when(embeddings.embed("보관 방법은?")).thenReturn(vector);
        var result = List.of(new DrugChunkSearchResponse(1, "198601285", "가상제품", "업체",
                "STORAGE", "보관법", 0, "보관 내용", 0.9, "출처", null, 1));
        when(repository.search("198601285", "bge-m3", Arrays.toString(vector), 5)).thenReturn(result);
        assertEquals(result, service.search("198601285", new DrugChunkSearchRequest("보관 방법은?", null)));
        var order = inOrder(repository, embeddings);
        order.verify(repository).requireSearchReady("198601285", "bge-m3");
        order.verify(embeddings).embed("보관 방법은?");
        order.verify(repository).search("198601285", "bge-m3", Arrays.toString(vector), 5);
    }

    @Test
    void notReadySkipsModelCall() {
        doThrow(new DrugEmbeddingException(HttpStatus.CONFLICT, "DRUG_SEARCH_NOT_READY", "준비 필요"))
                .when(repository).requireSearchReady("1", "bge-m3");
        assertThrows(DrugEmbeddingException.class,
                () -> service.search("1", new DrugChunkSearchRequest("질문", 3)));
        verifyNoInteractions(embeddings);
    }

    @Test
    void wrongDimensionsOrModelFailureSkipsSearch() {
        when(embeddings.embed("질문")).thenReturn(new float[3]);
        assertThrows(EmbeddingUnavailableException.class,
                () -> service.search("1", new DrugChunkSearchRequest("질문", 3)));
        when(embeddings.embed("질문")).thenThrow(new EmbeddingUnavailableException());
        assertThrows(EmbeddingUnavailableException.class,
                () -> service.search("1", new DrugChunkSearchRequest("질문", 3)));
        verify(repository, never()).search(anyString(), anyString(), anyString(), anyInt());
    }

    @Test
    void globalSearchChecksCompleteCorpusAndEmbedsQuestion() {
        float[] vector = new float[1024]; vector[0] = 1;
        var result = List.of(new DrugChunkSearchResponse(1, "1", "가상제품", "업체",
                "EFFICACY", "효능", 0, "효능 내용", 0.91, "출처", null, 1));
        when(embeddings.embed("소화불량 의약품")).thenReturn(vector);
        when(repository.searchAll("bge-m3", Arrays.toString(vector), 3)).thenReturn(result);

        assertEquals(result, service.searchAll(new DrugChunkSearchRequest("소화불량 의약품", 3)));
        var order = inOrder(repository, embeddings);
        order.verify(repository).requireGlobalSearchReady("bge-m3");
        order.verify(embeddings).embed("소화불량 의약품");
        order.verify(repository).searchAll("bge-m3", Arrays.toString(vector), 3);
    }

    @Test
    void incompleteCorpusStopsBeforeEmbeddingQuestion() {
        doThrow(new DrugEmbeddingException(HttpStatus.CONFLICT, "DRUG_CORPUS_NOT_READY", "남은 품목: 2"))
                .when(repository).requireGlobalSearchReady("bge-m3");

        assertThrows(DrugEmbeddingException.class,
                () -> service.searchAll(new DrugChunkSearchRequest("질문", null)));
        verifyNoInteractions(embeddings);
        verify(repository, never()).searchAll(anyString(), anyString(), anyInt());
    }
}
