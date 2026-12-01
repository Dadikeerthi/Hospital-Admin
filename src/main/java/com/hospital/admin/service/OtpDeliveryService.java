package com.hospital.admin.service;

/**
 * Extension point for delivering password-recovery OTPs over SMS or email.
 */
@FunctionalInterface
public interface OtpDeliveryService {

    void sendOtp(String recipient, String otp);
}