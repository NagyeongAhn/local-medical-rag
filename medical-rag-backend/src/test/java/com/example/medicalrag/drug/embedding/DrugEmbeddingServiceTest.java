package com.example.medicalrag.drug.embedding;

import com.example.medicalrag.ai.*;
import com.example.medicalrag.document.service.TextChunkService;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class DrugEmbeddingServiceTest {
    private final DrugVectorRepository repository = mock(DrugVectorRepository.class);
    private final EmbeddingService model = mock(EmbeddingService.class);
    private final DrugChunkSplitter splitter = new DrugChunkSplitter(new TextChunkService());
    private final DrugEmbeddingService service = new DrugEmbeddingService(repository, splitter, model, "bge-m3");

    private DrugVectorRepository.Snapshot snapshot(Map<DrugSection, String> sections) {
        return new DrugVectorRepository.Snapshot("1", "가상제품", "가상업체", 1, sections);
    }

    @Test
    void splitsWithinSectionsAndIncludesProductContext() {
        var chunks = splitter.split(snapshot(Map.of(DrugSection.EFFICACY, "가".repeat(1100),
                DrugSection.WARNING, "<p>경고 &amp; 주의</p><script>bad()</script>", DrugSection.STORAGE, "<p>&nbsp;</p>")));
        assertEquals(3, chunks.size());
        assertEquals(1000, chunks.get(0).content().length());
        assertEquals(300, chunks.get(1).content().length());
        assertEquals(DrugSection.WARNING, chunks.get(2).section());
        assertEquals(0, chunks.get(2).index());
        assertEquals("경고 & 주의", chunks.get(2).content());
        assertTrue(chunks.get(2).embeddingInput().contains("제품명: 가상제품"));
        assertTrue(chunks.get(2).embeddingInput().contains("항목: 경고"));
    }

    @Test
    void savesAfterAllEmbeddingsSucceed() {
        var snapshot = snapshot(Map.of(DrugSection.EFFICACY, "효능", DrugSection.WARNING, "경고"));
        when(repository.find("1")).thenReturn(snapshot);
        when(model.embed(anyString())).thenReturn(new float[1024]);
        var result = service.embed("1");
        assertEquals(2, result.sectionCount());
        assertEquals(2, result.chunkCount());
        var order = inOrder(model, repository);
        order.verify(repository).find("1");
        order.verify(model, times(2)).embed(anyString());
        order.verify(repository).replace(eq(snapshot), eq("bge-m3"), argThat(list -> list.size() == 2));
    }

    @Test
    void modelFailureDoesNotReplaceExistingData() {
        when(repository.find("1")).thenReturn(snapshot(Map.of(DrugSection.EFFICACY, "효능", DrugSection.WARNING, "경고")));
        when(model.embed(anyString())).thenReturn(new float[1024]).thenThrow(new EmbeddingUnavailableException());
        assertThrows(EmbeddingUnavailableException.class, () -> service.embed("1"));
        verify(repository, never()).replace(any(), any(), any());
    }

    @Test
    void invalidDimensionAndEmptyContentAreRejected() {
        when(repository.find("1")).thenReturn(snapshot(Map.of(DrugSection.EFFICACY, "효능")));
        when(model.embed(anyString())).thenReturn(new float[2]);
        assertThrows(EmbeddingUnavailableException.class, () -> service.embed("1"));
        when(repository.find("1")).thenReturn(snapshot(Map.of()));
        assertEquals("DRUG_NO_CONTENT", assertThrows(DrugEmbeddingException.class, () -> service.embed("1")).code);
        verify(repository, never()).replace(any(), any(), any());
    }
}
