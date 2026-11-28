package com.hospital.admin.exception;

/**
 * Thrown during authentication when credentials are invalid or the account is locked.
 */
public class AuthenticationException extends RuntimeException {
    public AuthenticationException(String message) {
        super(message);
    }
}
