package com.example.medicalrag.document.search;

import com.example.medicalrag.ai.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class DocumentVectorServiceTest {
    private final EmbeddingService embedding = mock(EmbeddingService.class);
    private final ChunkVectorRepository repository = mock(ChunkVectorRepository.class);
    private final DocumentVectorService service = new DocumentVectorService(embedding, repository, "bge-m3");
    private final UUID id = UUID.randomUUID();

    @Test
    void storesOnlyAfterAllChunksAreEmbedded() {
        when(repository.findChunks(id)).thenReturn(List.of(new ChunkVectorRepository.Chunk(1, "검사"),
                new ChunkVectorRepository.Chunk(2, "처방")));
        float[] vector = new float[1024]; vector[0] = 1;
        when(embedding.embed(anyString())).thenReturn(vector);
        assertEquals(2, service.index(id).chunkCount());
        var order = inOrder(embedding, repository);
        order.verify(repository).findChunks(id);
        order.verify(embedding).embed("검사");
        order.verify(embedding).embed("처방");
        order.verify(repository).saveAll(eq(id), eq("bge-m3"), argThat(rows -> rows.size() == 2));
    }

    @Test
    void failedEmbeddingDoesNotWritePartialResults() {
        when(repository.findChunks(id)).thenReturn(List.of(new ChunkVectorRepository.Chunk(1, "검사"),
                new ChunkVectorRepository.Chunk(2, "처방")));
        when(embedding.embed("검사")).thenReturn(new float[1024]);
        when(embedding.embed("처방")).thenThrow(new EmbeddingUnavailableException());
        assertThrows(EmbeddingUnavailableException.class, () -> service.index(id));
        verify(repository, never()).saveAll(any(), any(), any());
    }

    @Test
    void wrongDimensionsAreRejectedBeforeDatabaseWrite() {
        when(repository.findChunks(id)).thenReturn(List.of(new ChunkVectorRepository.Chunk(1, "검사")));
        when(embedding.embed("검사")).thenReturn(new float[]{1, 2});
        assertThrows(EmbeddingUnavailableException.class, () -> service.index(id));
        verify(repository, never()).saveAll(any(), any(), any());
    }

    @Test
    void queryUsesSameModelAndDefaultLimit() {
        when(embedding.embed("검사 결과")).thenReturn(new float[1024]);
        service.search(id, new ChunkSearchRequest("검사 결과", null));
        verify(repository).search(eq(id), eq("bge-m3"), anyString(), eq(5));
    }

    @Test
    void unindexedDocumentIsRejectedBeforeCallingModel() {
        doThrow(new DocumentSearchNotReadyException("임베딩이 필요합니다."))
                .when(repository).requireSearchReady(id, "bge-m3");
        assertThrows(DocumentSearchNotReadyException.class,
                () -> service.search(id, new ChunkSearchRequest("검사 결과", null)));
        verifyNoInteractions(embedding);
    }
}
