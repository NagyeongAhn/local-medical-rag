package com.example.medicalrag.document.search;

import com.example.medicalrag.common.error.GlobalExceptionHandler;
import com.example.medicalrag.document.exception.DocumentNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.UUID;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DocumentSearchControllerTest {
    private final DocumentVectorService service = mock(DocumentVectorService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new DocumentSearchController(service))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
    private final UUID id = UUID.randomUUID();

    @Test
    void rejectsInvalidSearchInput() throws Exception {
        for (String body : new String[]{"{}", "{\"query\":\"  \"}",
                "{\"query\":\"검사\",\"topK\":0}", "{\"query\":\"검사\",\"topK\":21}"}) {
            mvc.perform(post("/api/documents/" + id + "/search").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
        verifyNoInteractions(service);
    }

    @Test
    void returnsConflictForUnindexedDocument() throws Exception {
        when(service.search(eq(id), any())).thenThrow(new DocumentSearchNotReadyException("임베딩이 필요합니다."));
        mvc.perform(post("/api/documents/" + id + "/search").contentType(MediaType.APPLICATION_JSON)
                .content("{\"query\":\"검사 결과\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DOCUMENT_NOT_INDEXED"));
    }

    @Test
    void indexingMissingDocumentReturnsNotFound() throws Exception {
        when(service.index(id)).thenThrow(new DocumentNotFoundException(id));
        mvc.perform(post("/api/documents/" + id + "/embeddings"))
                .andExpect(status().isNotFound());
    }
}
