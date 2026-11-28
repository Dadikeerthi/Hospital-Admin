package com.hospital.admin.exception;

/**
 * Thrown when a hospital's license has expired and blocks access to protected features.
 */
public class LicenseExpiredException extends RuntimeException {
    public LicenseExpiredException(String message) {
        super(message);
    }
}
