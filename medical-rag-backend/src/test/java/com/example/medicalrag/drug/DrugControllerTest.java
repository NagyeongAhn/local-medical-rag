package com.example.medicalrag.drug;

import com.example.medicalrag.common.error.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DrugControllerTest {
    private final MfdsDrugClient client = mock(MfdsDrugClient.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new DrugController(client))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void queryParametersAreBoundAndReturned() throws Exception {
        when(client.search(any())).thenReturn(new DrugSearchResponse(1, 3, 0, List.of()));
        mvc.perform(get("/api/drugs").param("itemName", "타이레놀").param("numOfRows", "3"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty());
        verify(client).search(new DrugSearchRequest("타이레놀", null, null, 3));
    }

    @Test
    void invalidPaginationDoesNotCallProvider() throws Exception {
        mvc.perform(get("/api/drugs").param("pageNo", "0").param("numOfRows", "101"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        verifyNoInteractions(client);
    }

    @Test
    void providerAuthenticationFailureReturnsSanitizedError() throws Exception {
        when(client.search(any())).thenThrow(new MfdsApiException(HttpStatus.SERVICE_UNAVAILABLE,
                "MFDS_AUTH_ERROR", "인증 확인 필요"));
        mvc.perform(get("/api/drugs")).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("MFDS_AUTH_ERROR"));
    }
}
