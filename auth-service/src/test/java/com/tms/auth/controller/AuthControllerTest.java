package com.tms.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tms.auth.config.SecurityConfig;
import com.tms.auth.dto.AuthDtos.DriverInviteRequest;
import com.tms.auth.dto.AuthDtos.LoginRequest;
import com.tms.auth.dto.AuthDtos.AuthTokenResponse;
import com.tms.auth.enums.Role;
import com.tms.auth.security.AuthPrincipal;
import com.tms.auth.security.JwtAuthenticationFilter;
import com.tms.auth.security.JwtService;
import com.tms.auth.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void login_validPayload_isPublicAndReturns200() throws Exception {
        when(authService.login(any(LoginRequest.class)))
                .thenReturn(new AuthTokenResponse("jwt", "ref", "Bearer", 900, 1L, Role.OWNER, 10L));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("owner@tms.in", "StrongPass@1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("jwt"))
                .andExpect(jsonPath("$.role").value("OWNER"));
    }

    @Test
    void getMe_withoutToken_returns401JsonError() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/v1/auth/me"));
    }

    @Test
    void inviteDriver_withDriverRole_returns403Forbidden() throws Exception {
        when(jwtService.parseAccessToken("driver-token"))
                .thenReturn(new AuthPrincipal(2L, "driver@tms.in", Role.DRIVER, 10L));

        mockMvc.perform(post("/api/v1/auth/driver/invite")
                        .header("Authorization", "Bearer driver-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new DriverInviteRequest("d2@tms.in", "+919800000002"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }
}
