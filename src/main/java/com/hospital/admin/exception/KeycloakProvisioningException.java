package com.hospital.admin.exception;

/**
 * Indicates that a required Keycloak user-provisioning step did not complete.
 */
public class KeycloakProvisioningException extends RuntimeException {

    public KeycloakProvisioningException(String message) {
        super(message);
    }
}