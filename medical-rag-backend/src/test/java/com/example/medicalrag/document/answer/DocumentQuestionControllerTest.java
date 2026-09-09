package com.example.medicalrag.document.answer;

import com.example.medicalrag.common.error.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.List;
import java.util.UUID;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DocumentQuestionControllerTest {
    private final DocumentAnswerService service = mock(DocumentAnswerService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new DocumentQuestionController(service))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
    private final UUID id = UUID.randomUUID();
    private final String url = "/api/documents/" + id + "/questions";

    @Test
    void returnsAnswerWithSourceMetadata() throws Exception {
        when(service.answer(eq(id), any())).thenReturn(new DocumentAnswerResponse(id, "접수 코드?", "BLUE-4729 [S1]",
                List.of(new AnswerSource("S1", 10, id, "가상.pdf", 1, 0, "접수 코드 BLUE-4729", 0.8))));
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"접수 코드?\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.answer").value("BLUE-4729 [S1]"))
                .andExpect(jsonPath("$.sources[0].sourceId").value("S1"))
                .andExpect(jsonPath("$.sources[0].pageNumber").value(1))
                .andExpect(jsonPath("$.sources[0].documentId").value(id.toString()));
    }

    @Test
    void rejectsBlankLongQuestionsAndInvalidLimits() throws Exception {
        for (String body : List.of("{}", "{\"question\":\" \"}",
                "{\"question\":\"" + "가".repeat(1001) + "\"}",
                "{\"question\":\"코드?\",\"topK\":0}", "{\"question\":\"코드?\",\"topK\":6}")) {
            mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
        verifyNoInteractions(service);
    }

    @Test
    void invalidModelOutputReturnsBadGateway() throws Exception {
        when(service.answer(eq(id), any())).thenThrow(new AnswerGenerationException());
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"코드?\"}"))
                .andExpect(status().isBadGateway()).andExpect(jsonPath("$.code").value("INVALID_AI_RESPONSE"));
    }

    @Test
    void unavailableChatReturnsServiceUnavailable() throws Exception {
        when(service.answer(eq(id), any())).thenThrow(new ChatUnavailableException(new RuntimeException()));
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"코드?\"}"))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("CHAT_UNAVAILABLE"));
    }
}
