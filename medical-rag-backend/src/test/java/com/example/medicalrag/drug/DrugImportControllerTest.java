package com.example.medicalrag.drug;

import com.example.medicalrag.common.error.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DrugImportControllerTest {
    private final DrugImportService service = mock(DrugImportService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new DrugImportController(service))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void acceptsPageImportAndReturnsCounts() throws Exception {
        when(service.importPage(any())).thenReturn(new DrugImportResponse(1, 10, 4780, 10, 10, true));
        mvc.perform(post("/api/drugs/import").contentType(MediaType.APPLICATION_JSON)
                .content("{\"pageNo\":1,\"numOfRows\":10}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.savedCount").value(10))
                .andExpect(jsonPath("$.hasNext").value(true));
        verify(service).importPage(new DrugSearchRequest(null, null, 1, 10));
    }

    @Test
    void invalidPageIsRejectedBeforeImport() throws Exception {
        mvc.perform(post("/api/drugs/import").contentType(MediaType.APPLICATION_JSON)
                .content("{\"pageNo\":0,\"numOfRows\":101}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
