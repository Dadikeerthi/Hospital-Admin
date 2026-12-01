package com.hospital.admin.controller;

import com.hospital.admin.dto.LoginResponse;
import com.hospital.admin.exception.AuthenticationException;
import com.hospital.admin.exception.GlobalExceptionHandler;
import com.hospital.admin.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerIntegrationTest {

    private final AuthService authService = mock(AuthService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void loginEndpointReturnsTheBearerTokenAndHospitalAssociation() throws Exception {
        when(authService.login(any())).thenReturn(LoginResponse.builder()
                .accessToken("mocked-access-token")
                .tokenType("Bearer")
                .expiresIn(600)
                .employeeId(17L)
                .hospitalId(42L)
                .name("Morgan Admin")
                .role("HOSPITAL_ADMIN")
                .build());

        mockMvc.perform(post("/api/v1/hospital-admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier":"admin@example.test","password":"test-password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("mocked-access-token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(600))
                .andExpect(jsonPath("$.employeeId").value(17))
                .andExpect(jsonPath("$.hospitalId").value(42))
                .andExpect(jsonPath("$.role").value("HOSPITAL_ADMIN"));
    }

    @Test
    void loginEndpointReturnsUnauthorizedForInvalidCredentials() throws Exception {
        when(authService.login(any())).thenThrow(new AuthenticationException("Invalid credentials"));

        mockMvc.perform(post("/api/v1/hospital-admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier":"admin@example.test","password":"wrong-password"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid credentials"));
    }
}