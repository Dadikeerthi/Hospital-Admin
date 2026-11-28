package com.hospital.admin.service;

import com.hospital.admin.dto.LoginRequest;
import com.hospital.admin.dto.LoginResponse;

/**
 * Authentication and OTP password recovery service contract.
 */
public interface AuthService {
    LoginResponse login(LoginRequest request);
    void forgotPassword(String identifier);
    String verifyOtp(String identifier, String otp);
    void resetPassword(String resetToken, String newPassword, String confirmPassword);
}
