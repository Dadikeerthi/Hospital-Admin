package com.hospital.admin.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Configuration for the Hospital Admin password-recovery OTP flow.
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.otp")
public class OtpProperties {

    private final Environment environment;
    private boolean useFixed;
    private String fixedCode;
    private long expiryMinutes = 10;
    private int maxAttempts = 5;

    public OtpProperties(Environment environment) {
        this.environment = environment;
    }

    @PostConstruct
    void validate() {
        if (expiryMinutes <= 0) {
            throw new IllegalStateException("OTP expiry-minutes must be greater than zero");
        }
        if (maxAttempts <= 0) {
            throw new IllegalStateException("OTP max-attempts must be greater than zero");
        }
        if (useFixed) {
            String[] activeProfiles = environment.getActiveProfiles();
            if (activeProfiles.length != 1 || !"local".equals(activeProfiles[0])) {
                throw new IllegalStateException("Fixed OTP is allowed only with the local profile");
            }
            if (fixedCode == null || !fixedCode.matches("\\d{6}")) {
                throw new IllegalStateException(
                        "A six-digit app.otp.fixed-code is required when fixed OTP is enabled");
            }
        }
    }
}