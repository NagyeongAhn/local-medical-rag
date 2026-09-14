package com.example.medicalrag.auth;
import com.example.medicalrag.document.repository.*;
import com.example.medicalrag.document.service.*;
import com.example.medicalrag.document.search.ChunkVectorRepository;
import com.example.medicalrag.document.exception.DocumentNotFoundException;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DocumentOwnershipTest {
    private final UUID owner = UUID.randomUUID();
    @BeforeEach void authenticate() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(owner, null, List.of()));
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    @Test void listAndDeleteUseCurrentOwnerAndHideOtherUsersDocuments() {
        var documents = mock(MedicalDocumentRepository.class);
        var service = new DocumentService(documents, mock(MedicalDocumentPageRepository.class),
                mock(MedicalDocumentChunkRepository.class), new TextChunkService());
        when(documents.findAllByOwnerIdOrderByCreatedAtDesc(owner)).thenReturn(List.of());
        assertTrue(service.findAll().isEmpty());
        verify(documents).findAllByOwnerIdOrderByCreatedAtDesc(owner);
        var otherDocument = UUID.randomUUID();
        when(documents.findByIdAndOwnerId(otherDocument, owner)).thenReturn(Optional.empty());
        assertThrows(DocumentNotFoundException.class, () -> service.delete(otherDocument));
        verify(documents, never()).delete(org.mockito.ArgumentMatchers.any());
    }
    @Test void embeddingSearchAndCombinedRagCannotReadAnotherOwnersChunks() {
        var jdbc = mock(JdbcTemplate.class);
        var repository = new ChunkVectorRepository(jdbc);
        var document = UUID.randomUUID();
        String query = "SELECT id FROM medical_document WHERE id = ? AND owner_id = ?";
        when(jdbc.queryForList(query, UUID.class, document, owner)).thenReturn(List.of());
        assertThrows(DocumentNotFoundException.class, () -> repository.findChunks(document));
        assertThrows(DocumentNotFoundException.class, () -> repository.requireSearchReady(document, "bge-m3"));
        assertThrows(DocumentNotFoundException.class, () -> repository.search(document, "bge-m3", "[1]", 3));
        verify(jdbc, times(3)).queryForList(query, UUID.class, document, owner);
        verifyNoMoreInteractions(jdbc);
    }
}
