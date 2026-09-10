package com.example.medicalrag.drug;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import tools.jackson.databind.ObjectMapper;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DrugImportServiceTest {
    private final MfdsDrugClient client = mock(MfdsDrugClient.class);
    private final DrugRepository repository = mock(DrugRepository.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final TransactionStatus transaction = mock(TransactionStatus.class);
    private final DrugImportService service = new DrugImportService(client, repository, new ObjectMapper(), transactions);
    private final DrugSearchRequest request = new DrugSearchRequest(null, null, 1, 10);

    private DrugInfo info(String id, String name) {
        return new DrugInfo(id, name, "업체", "효능", "사용법", null, "주의사항", null,
                null, "보관법", "20200101", "20260910", null);
    }

    @Test
    void fetchesBeforeTransactionAndPreservesFieldsAndPayload() {
        when(client.search(request)).thenReturn(new DrugSearchResponse(1, 10, 20, List.of(info("1", "테스트약"))));
        when(transactions.getTransaction(any())).thenReturn(transaction);
        var result = service.importPage(request);
        assertEquals(1, result.savedCount());
        assertEquals(1, result.fetchedCount());
        assertTrue(result.hasNext());
        var capture = ArgumentCaptor.forClass(Drug.class);
        var order = inOrder(client, transactions, repository);
        order.verify(client).search(request);
        order.verify(transactions).getTransaction(any());
        order.verify(repository).upsert(capture.capture());
        order.verify(transactions).commit(transaction);
        Drug drug = capture.getValue();
        assertEquals("1", drug.getItemSeq());
        assertEquals("효능", drug.getEfficacy());
        assertEquals("주의사항", drug.getPrecautions());
        assertNull(drug.getInteractions());
        assertTrue(drug.getSourcePayload().contains("테스트약"));
        assertNotNull(drug.getFetchedAt());
    }

    @Test
    void duplicatesInOnePageAreSavedOnce() {
        when(client.search(request)).thenReturn(new DrugSearchResponse(1, 10, 2,
                List.of(info("1", "이전 이름"), info("1", "새 이름"))));
        when(transactions.getTransaction(any())).thenReturn(transaction);
        var result = service.importPage(request);
        assertEquals(2, result.fetchedCount());
        assertEquals(1, result.savedCount());
        assertFalse(result.hasNext());
        verify(repository).upsert(argThat(drug -> drug.getItemName().equals("새 이름")));
    }

    @Test
    void databaseFailureRollsBackWholePage() {
        when(client.search(request)).thenReturn(new DrugSearchResponse(1, 10, 2,
                List.of(info("1", "약1"), info("2", "약2"))));
        when(transactions.getTransaction(any())).thenReturn(transaction);
        when(repository.upsert(any())).thenReturn(1).thenThrow(new IllegalStateException("DB failure"));
        assertThrows(IllegalStateException.class, () -> service.importPage(request));
        verify(transactions).rollback(transaction);
        verify(transactions, never()).commit(any());
    }

    @Test
    void apiFailureDoesNotStartTransaction() {
        when(client.search(request)).thenThrow(new MfdsApiException(HttpStatus.BAD_GATEWAY, "MFDS_UNAVAILABLE", "오류"));
        assertThrows(MfdsApiException.class, () -> service.importPage(request));
        verifyNoInteractions(repository, transactions);
    }

    @Test
    void emptyResultsDoNotWriteAnything() {
        when(client.search(request)).thenReturn(new DrugSearchResponse(1, 10, 0, List.of()));
        assertEquals(0, service.importPage(request).savedCount());
        verifyNoInteractions(repository, transactions);
    }
}
