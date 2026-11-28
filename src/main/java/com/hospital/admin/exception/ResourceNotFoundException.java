package com.hospital.admin.exception;

/**
 * Thrown when a required resource (hospital type, hospital, employee, etc.) cannot be found.
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
