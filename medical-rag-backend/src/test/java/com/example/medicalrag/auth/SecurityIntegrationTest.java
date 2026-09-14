package com.example.medicalrag.auth;

import org.junit.jupiter.api.*;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SecurityIntegrationTest {
    @Configuration @EnableWebSecurity @EnableWebMvc @Import(SecurityConfig.class)
    static class Config {
        @Bean TokenService tokens() { return mock(TokenService.class); }
        @Bean AuthService auth() { return mock(AuthService.class); }
        @Bean AuthController controller(AuthService auth, TokenService tokens) { return new AuthController(auth, tokens); }
        @Bean ProtectedController protectedController() { return new ProtectedController(); }
    }
    @RestController static class ProtectedController {
        @GetMapping("/api/test") String id() { return CurrentUser.id().toString(); }
    }
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private TokenService tokens;
    @BeforeEach void setup() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(Config.class);
        context.refresh();
        tokens = context.getBean(TokenService.class);
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }
    @AfterEach void cleanup() { context.close(); }
    @Test void missingAndExpiredTokensAreRejected() throws Exception {
        mvc.perform(get("/api/test")).andExpect(status().isUnauthorized());
        when(tokens.authenticate("expired")).thenReturn(Optional.empty());
        mvc.perform(get("/api/test").header("Authorization", "Bearer expired"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }
    @Test void validTokenIdentifiesUserAndLogoutRevokesIt() throws Exception {
        var id = UUID.randomUUID();
        when(tokens.authenticate("valid")).thenReturn(Optional.of(id));
        mvc.perform(get("/api/test").header("Authorization", "Bearer valid"))
                .andExpect(status().isOk()).andExpect(content().string(id.toString()));
        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer valid"))
                .andExpect(status().isNoContent());
        verify(tokens).revoke("valid");
        mvc.perform(get("/api/test")).andExpect(status().isUnauthorized());
    }
    @Test void registrationAndLoginArePublicAndOtherApisRequireLogin() throws Exception {
        String body = "{\"email\":\"test@example.com\",\"password\":\"password123\"}";
        mvc.perform(post("/api/auth/register").contentType("application/json").content(body))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/auth/login").contentType("application/json").content(body))
                .andExpect(status().isOk());
        for (String path : List.of("/api/documents", "/api/drugs/search", "/api/rag/questions")) {
            mvc.perform(post(path)).andExpect(status().isUnauthorized());
        }
    }
}
