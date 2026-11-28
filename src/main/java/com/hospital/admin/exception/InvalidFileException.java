package com.hospital.admin.exception;

/**
 * Thrown by HospitalLicenseStorageService when the uploaded file is empty,
 * too large, or of an unsupported type.
 */
public class InvalidFileException extends RuntimeException {
    public InvalidFileException(String message) {
        super(message);
    }
}
