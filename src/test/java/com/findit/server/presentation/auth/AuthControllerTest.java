package com.findit.server.presentation.auth;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.findit.server.application.auth.AuthApplicationService;
import com.findit.server.application.auth.PasswordResetService;
import com.findit.server.application.auth.dto.AuthTokenResponse;
import com.findit.server.application.auth.dto.AuthUser;
import com.findit.server.config.TestMeterRegistryConfig;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Import(TestMeterRegistryConfig.class)
public class AuthControllerTest {

    @TestConfiguration
    static class ServiceMockConfig {
        @Bean
        public AuthApplicationService authService() {
            return Mockito.mock(AuthApplicationService.class);
        }

        @Bean
        public PasswordResetService passwordResetService() {
            return Mockito.mock(PasswordResetService.class);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthApplicationService authService;

    @Autowired
    private ObjectMapper objectMapper;

    private AuthTokenResponse sampleTokens() {
        AuthUser user = new AuthUser("u-1", "user@example.com", "길동", "서울특별시", "강남구", "", null, true, false);
        return AuthTokenResponse.of("access-token", "refresh-token", 3600, user);
    }

    @Test
    void signUp_returnsTokens() throws Exception {
        when(authService.signUp(any())).thenReturn(sampleTokens());

        var body = Map.of(
            "email", "user@example.com",
            "password", "password123",
            "nickname", "길동");

        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data.accessToken").value("access-token"))
            .andExpect(jsonPath("$.data.user.email").value("user@example.com"));
    }

    @Test
    void login_returnsTokens() throws Exception {
        when(authService.login(any())).thenReturn(sampleTokens());

        var body = Map.of("email", "user@example.com", "password", "password123");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.data.refreshToken").value("refresh-token"));
    }

    @Test
    void signUp_validationError_returns400() throws Exception {
        var body = Map.of("email", "not-an-email", "password", "123");

        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isBadRequest());
    }
}
