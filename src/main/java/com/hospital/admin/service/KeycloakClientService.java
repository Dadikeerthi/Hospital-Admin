package com.hospital.admin.service;

import com.hospital.admin.config.KeycloakProperties;
import com.hospital.admin.exception.AuthenticationException;
import com.hospital.admin.exception.KeycloakProvisioningException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Integrates with Keycloak for user provisioning, password grant login, and password resets.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class KeycloakClientService {

    private static final ObjectMapper OAUTH_ERROR_MAPPER = new ObjectMapper();
    private static final Set<String> SAFE_OAUTH_ERROR_CODES = Set.of(
            "access_denied", "invalid_client", "invalid_grant", "invalid_request", "invalid_scope",
            "server_error", "temporarily_unavailable", "unauthorized_client", "unsupported_grant_type");

    private final KeycloakProperties keycloakProperties;
    private final RestClient restClient;

    /**
     * Authenticates a user against Keycloak using the OAuth2 password grant.
     */
    public Map<String, Object> login(String username, String password) {
        String tokenUrl = keycloakProperties.getServerUrl()
                + "/realms/" + keycloakProperties.getRealm()
                + "/protocol/openid-connect/token";

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "password");
        form.add("client_id", keycloakProperties.getClientId());
        if (keycloakProperties.getClientSecret() != null && !keycloakProperties.getClientSecret().isBlank()) {
            form.add("client_secret", keycloakProperties.getClientSecret());
        }
        form.add("username", username);
        form.add("password", password);

        try {
            return restClient.post()
                    .uri(tokenUrl)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
        } catch (RestClientResponseException e) {
            log.warn("LOGIN_DIAGNOSTIC stage=KEYCLOAK_TOKEN_REQUEST_FAILED status={} error={}",
                    e.getStatusCode().value(), safeOauthErrorCode(e));
            if (e.getStatusCode().is4xxClientError()) {
                throw new AuthenticationException("Invalid credentials");
            }
            throw e;
        } catch (RestClientException e) {
            log.warn("LOGIN_DIAGNOSTIC stage=KEYCLOAK_TOKEN_REQUEST_FAILED status=unavailable error=unknown");
            throw e;
        }
    }

    private static String safeOauthErrorCode(RestClientResponseException exception) {
        try {
            JsonNode error = OAUTH_ERROR_MAPPER.readTree(exception.getResponseBodyAsByteArray()).get("error");
            if (error != null && error.isTextual() && SAFE_OAUTH_ERROR_CODES.contains(error.textValue())) {
                return error.textValue();
            }
        } catch (Exception ignored) {
            // Response bodies are never included in diagnostic logs.
        }
        return "unknown";
    }

    /**
     * Creates a new user in Keycloak and returns the generated Keycloak user UUID.
     */
    public String createHospitalAdminUser(String email, String fullName, String password, String roleName) {
        String adminToken;
        try {
            adminToken = getAdminAccessToken();
        } catch (RuntimeException e) {
            throw new KeycloakProvisioningException("Could not authenticate with the Keycloak administration API");
        }
        String usersUrl = keycloakProperties.getServerUrl()
                + "/admin/realms/" + keycloakProperties.getRealm() + "/users";

        Map<String, Object> payload = Map.of(
                "username", email,
                "email", email,
                "firstName", fullName,
                "enabled", true,
                "emailVerified", true,
                "credentials", List.of(Map.of(
                        "type", "password",
                        "value", password,
                        "temporary", false
                ))
        );

        ResponseEntity<Void> response;
        try {
            response = restClient.post()
                    .uri(usersUrl)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException e) {
            throw new KeycloakProvisioningException("Could not create Hospital Admin in Keycloak");
        }

        String createdUserId = extractCreatedUserId(response.getHeaders().getLocation());
        try {
            String subject = verifyCreatedUserId(adminToken, createdUserId);
            Map<String, Object> role = findRequiredRealmRole(adminToken, roleName);
            assignRequiredRealmRole(adminToken, subject, role, roleName);
            verifyRequiredRealmRoleAssignment(adminToken, subject, role, roleName);
            return subject;
        } catch (KeycloakProvisioningException e) {
            deleteUser(adminToken, createdUserId);
            throw e;
        } catch (RuntimeException e) {
            deleteUser(adminToken, createdUserId);
            throw new KeycloakProvisioningException("Could not complete Hospital Admin provisioning in Keycloak");
        }
    }

    private String extractCreatedUserId(URI location) {
        if (location == null || location.getPath() == null) {
            throw new KeycloakProvisioningException("Keycloak did not return the created Hospital Admin ID");
        }
        String path = location.getPath();
        int usersPathIndex = path.lastIndexOf("/users/");
        String userId = usersPathIndex < 0 ? "" : path.substring(usersPathIndex + "/users/".length());
        if (userId.isBlank() || userId.contains("/")) {
            throw new KeycloakProvisioningException("Keycloak did not return a valid created Hospital Admin ID");
        }
        return userId;
    }

    private String verifyCreatedUserId(String adminToken, String createdUserId) {
        String userUrl = keycloakProperties.getServerUrl()
                + "/admin/realms/" + keycloakProperties.getRealm() + "/users/" + createdUserId;
        try {
            Map<String, Object> user = restClient.get()
                    .uri(userUrl)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            Object verifiedId = user != null ? user.get("id") : null;
            if (createdUserId.equals(verifiedId)) {
                return createdUserId;
            }
            throw new KeycloakProvisioningException("Keycloak did not confirm the created Hospital Admin ID");
        } catch (KeycloakProvisioningException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new KeycloakProvisioningException("Could not verify the created Hospital Admin in Keycloak");
        }
    }

    private Map<String, Object> findRequiredRealmRole(String adminToken, String roleName) {
        String roleUrl = keycloakProperties.getServerUrl()
                + "/admin/realms/" + keycloakProperties.getRealm() + "/roles/" + roleName;
        Map<String, Object> role;
        try {
            role = restClient.get()
                    .uri(roleUrl)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                throw new KeycloakProvisioningException(
                        "Required Keycloak realm role '" + roleName + "' is not configured");
            }
            throw new KeycloakProvisioningException("Could not retrieve required Keycloak realm role '" + roleName + "'");
        } catch (RuntimeException e) {
            throw new KeycloakProvisioningException("Could not retrieve required Keycloak realm role '" + roleName + "'");
        }
        if (role == null || !roleName.equals(role.get("name"))
                || !(role.get("id") instanceof String roleId) || roleId.isBlank()) {
            throw new KeycloakProvisioningException(
                    "Required Keycloak realm role '" + roleName + "' is not configured");
        }
        return role;
    }

    private void assignRequiredRealmRole(String adminToken, String userId,
                                         Map<String, Object> role, String roleName) {
        String mappingUrl = keycloakProperties.getServerUrl()
                + "/admin/realms/" + keycloakProperties.getRealm()
                + "/users/" + userId + "/role-mappings/realm";
        try {
            restClient.post()
                    .uri(mappingUrl)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(List.of(role))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException e) {
            throw new KeycloakProvisioningException(
                    "Failed to assign required Keycloak realm role '" + roleName + "'");
        }
    }

    private void verifyRequiredRealmRoleAssignment(String adminToken, String userId,
                                                    Map<String, Object> role, String roleName) {
        String mappingUrl = keycloakProperties.getServerUrl()
                + "/admin/realms/" + keycloakProperties.getRealm()
                + "/users/" + userId + "/role-mappings/realm";
        try {
            List<Map<String, Object>> mappings = restClient.get()
                    .uri(mappingUrl)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            Object roleId = role.get("id");
            boolean assigned = mappings != null && mappings.stream().anyMatch(mapping ->
                    roleId.equals(mapping.get("id")) && roleName.equals(mapping.get("name")));
            if (assigned) {
                return;
            }
        } catch (RuntimeException e) {
            throw new KeycloakProvisioningException(
                    "Could not verify assignment of required Keycloak realm role '" + roleName + "'");
        }
        throw new KeycloakProvisioningException(
                "Could not verify assignment of required Keycloak realm role '" + roleName + "'");
    }

    /**
     * Deletes a Keycloak user (used for rollback when DB registration fails).
     */
    public void deleteUser(String keycloakUserId) {
        if (keycloakUserId == null || keycloakUserId.isBlank()) {
            return;
        }
        try {
            String adminToken = getAdminAccessToken();
            deleteUser(adminToken, keycloakUserId);
        } catch (Exception e) {
            log.warn("Failed to roll back Keycloak user ({})", e.getClass().getSimpleName());
        }
    }

    private void deleteUser(String adminToken, String keycloakUserId) {
        String userUrl = keycloakProperties.getServerUrl()
                + "/admin/realms/" + keycloakProperties.getRealm() + "/users/" + keycloakUserId;
        try {
            restClient.delete()
                    .uri(userUrl)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException e) {
            log.warn("Failed to roll back Keycloak user ({})", e.getClass().getSimpleName());
        }
    }

    /**
     * Resets a user's password in Keycloak via the Admin REST API.
     */
    public void resetUserPassword(String keycloakUserId, String newPassword) {
        String adminToken = getAdminAccessToken();
        String url = keycloakProperties.getServerUrl()
                + "/admin/realms/" + keycloakProperties.getRealm()
                + "/users/" + keycloakUserId + "/reset-password";

        Map<String, Object> body = Map.of(
                "type", "password",
                "value", newPassword,
                "temporary", false
        );

        restClient.put()
                .uri(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }

    private String getAdminAccessToken() {
        String tokenUrl = keycloakProperties.getServerUrl()
                + "/realms/master/protocol/openid-connect/token";

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "password");
        form.add("client_id", keycloakProperties.getAdmin().getClientId());
        form.add("username", keycloakProperties.getAdmin().getUsername());
        form.add("password", keycloakProperties.getAdmin().getPassword());

        Map<String, Object> tokenResp = restClient.post()
                .uri(tokenUrl)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

        if (tokenResp == null || !tokenResp.containsKey("access_token")) {
            throw new IllegalStateException("Failed to obtain Keycloak admin access token");
        }
        return String.valueOf(tokenResp.get("access_token"));
    }

}
