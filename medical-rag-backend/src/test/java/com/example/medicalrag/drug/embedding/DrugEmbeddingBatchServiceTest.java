package com.example.medicalrag.drug.embedding;

import com.example.medicalrag.ai.EmbeddingUnavailableException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DrugEmbeddingBatchServiceTest {
    private final DrugVectorRepository repository = mock(DrugVectorRepository.class);
    private final DrugEmbeddingService embeddingService = mock(DrugEmbeddingService.class);
    private final DrugChunkSplitter splitter = mock(DrugChunkSplitter.class);
    private final DrugEmbeddingBatchService service = new DrugEmbeddingBatchService(
            repository, embeddingService, splitter, "bge-m3");

    private DrugVectorRepository.Snapshot snapshot(String itemSeq) {
        return new DrugVectorRepository.Snapshot(itemSeq, "가상제품", "가상업체", 1,
                Map.of(DrugSection.EFFICACY, "효능"));
    }

    @Test
    void embedsPendingDrugsAndMarksEmptyDrugAsSkipped() {
        var first = snapshot("1");
        var empty = snapshot("2");
        when(repository.findPendingItemSeqs("bge-m3", 10)).thenReturn(List.of("1", "2"));
        when(repository.find("1")).thenReturn(first);
        when(repository.find("2")).thenReturn(empty);
        when(splitter.split(first)).thenReturn(List.of(new DrugChunkSplitter.Chunk(
                DrugSection.EFFICACY, 0, "효능", "제품명: 가상제품\n내용: 효능")));
        when(splitter.split(empty)).thenReturn(List.of());
        when(embeddingService.embed("1")).thenReturn(
                new DrugEmbeddingService.Result("1", "bge-m3", 1024, 2, 3));
        when(repository.countPending("bge-m3")).thenReturn(7L);

        var result = service.embedNext(new DrugEmbeddingBatchRequest(null));

        assertEquals(2, result.selectedCount());
        assertEquals(1, result.embeddedCount());
        assertEquals(1, result.skippedCount());
        assertEquals(3, result.chunkCount());
        assertEquals(7, result.remainingCount());
        assertTrue(result.hasNext());
        assertEquals(List.of("1"), result.embeddedItemSeqs());
        assertEquals(List.of("2"), result.skippedItemSeqs());
        verify(repository).markNoContent(empty);
    }

    @Test
    void modelFailureStopsBatchAndKeepsCompletedItemsRetryableByRepositoryState() {
        var first = snapshot("1");
        var second = snapshot("2");
        when(repository.findPendingItemSeqs("bge-m3", 2)).thenReturn(List.of("1", "2"));
        when(repository.find("1")).thenReturn(first);
        when(repository.find("2")).thenReturn(second);
        when(splitter.split(any())).thenReturn(List.of(new DrugChunkSplitter.Chunk(
                DrugSection.EFFICACY, 0, "효능", "입력")));
        when(embeddingService.embed("1")).thenReturn(
                new DrugEmbeddingService.Result("1", "bge-m3", 1024, 1, 1));
        when(embeddingService.embed("2")).thenThrow(new EmbeddingUnavailableException());

        assertThrows(EmbeddingUnavailableException.class,
                () -> service.embedNext(new DrugEmbeddingBatchRequest(2)));
        verify(embeddingService).embed("1");
        verify(embeddingService).embed("2");
        verify(repository, never()).countPending(anyString());
    }

    @Test
    void emptyQueueReturnsCompletedProgress() {
        when(repository.findPendingItemSeqs("bge-m3", 5)).thenReturn(List.of());
        when(repository.countPending("bge-m3")).thenReturn(0L);

        var result = service.embedNext(new DrugEmbeddingBatchRequest(5));

        assertEquals(0, result.selectedCount());
        assertFalse(result.hasNext());
        verifyNoInteractions(embeddingService, splitter);
    }
}
