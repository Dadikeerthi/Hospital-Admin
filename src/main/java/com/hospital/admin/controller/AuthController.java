package com.hospital.admin.controller;

import com.hospital.admin.dto.ForgotPasswordRequest;
import com.hospital.admin.dto.LoginRequest;
import com.hospital.admin.dto.LoginResponse;
import com.hospital.admin.dto.ResetPasswordRequest;
import com.hospital.admin.dto.VerifyOtpRequest;
import com.hospital.admin.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Authentication endpoints – login, forgot-password, verify-otp, and reset-password.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/hospital-admin/auth")
@Tag(name = "Authentication", description = "Keycloak login and OTP password recovery")
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "Login with phone or email and password")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Login successful",
                    content = @Content(schema = @Schema(implementation = LoginResponse.class))),
            @ApiResponse(responseCode = "401", description = "Invalid credentials", content = @Content)
    })
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody @Valid LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @Operation(summary = "Initiate password reset OTP by phone or email")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OTP initiated"),
            @ApiResponse(responseCode = "404", description = "Employee not found", content = @Content)
    })
    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(
            @RequestBody @Valid ForgotPasswordRequest request) {
        authService.forgotPassword(request.getIdentifier());
        return ResponseEntity.ok(Map.of("message", "OTP initiated successfully"));
    }

    @Operation(summary = "Verify OTP and obtain a single-use reset token")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OTP verified"),
            @ApiResponse(responseCode = "400", description = "Invalid or expired OTP", content = @Content)
    })
    @PostMapping("/verify-otp")
    public ResponseEntity<Map<String, Object>> verifyOtp(
            @RequestBody @Valid VerifyOtpRequest request) {
        String resetToken = authService.verifyOtp(request.getIdentifier(), request.getOtp());
        return ResponseEntity.ok(Map.of(
                "verified", true,
                "resetToken", resetToken
        ));
    }

    @Operation(summary = "Reset password in Keycloak using the verified reset token")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Password reset successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid token or passwords do not match", content = @Content)
    })
    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(
            @RequestBody @Valid ResetPasswordRequest request) {
        authService.resetPassword(request.getResetToken(), request.getNewPassword(), request.getConfirmPassword());
        return ResponseEntity.ok(Map.of("message", "Password reset successfully"));
    }
}
