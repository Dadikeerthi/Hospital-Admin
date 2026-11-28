package com.hospital.admin.exception;

/**
 * Thrown when a resource that must be unique (registration number, phone, email, etc.)
 * already exists in the database.
 */
public class DuplicateResourceException extends RuntimeException {
    public DuplicateResourceException(String message) {
        super(message);
    }
}
