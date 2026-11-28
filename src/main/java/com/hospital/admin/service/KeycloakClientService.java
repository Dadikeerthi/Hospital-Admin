package com.hospital.admin.service;

import com.hospital.admin.config.KeycloakProperties;
import com.hospital.admin.exception.AuthenticationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * Integrates with Keycloak for user provisioning, password grant login, and password resets.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class KeycloakClientService {

    private final KeycloakProperties keycloakProperties;
    private final RestClient restClient = RestClient.create();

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
        } catch (HttpClientErrorException e) {
            log.warn("Keycloak login failed for user {}: {}", username, e.getStatusCode());
            throw new AuthenticationException("Invalid credentials");
        }
    }

    /**
     * Creates a new user in Keycloak and returns the generated Keycloak user UUID.
     */
    public String createHospitalAdminUser(String email, String fullName, String password, String roleName) {
        String adminToken = getAdminAccessToken();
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

        ResponseEntity<Void> response = restClient.post()
                .uri(usersUrl)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .toBodilessEntity();

        URI location = response.getHeaders().getLocation();
        if (location == null) {
            throw new IllegalStateException("Keycloak did not return Location header for created user");
        }
        String path = location.getPath();
        String userId = path.substring(path.lastIndexOf('/') + 1);

        assignRealmRoleIfExists(adminToken, userId, roleName);
        return userId;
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
            String userUrl = keycloakProperties.getServerUrl()
                    + "/admin/realms/" + keycloakProperties.getRealm() + "/users/" + keycloakUserId;
            restClient.delete()
                    .uri(userUrl)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            log.warn("Failed to rollback Keycloak user {}: {}", keycloakUserId, e.getMessage());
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

    private void assignRealmRoleIfExists(String adminToken, String userId, String roleName) {
        try {
            String roleUrl = keycloakProperties.getServerUrl()
                    + "/admin/realms/" + keycloakProperties.getRealm() + "/roles/" + roleName;
            Map<String, Object> roleObj = restClient.get()
                    .uri(roleUrl)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            if (roleObj != null) {
                String mappingUrl = keycloakProperties.getServerUrl()
                        + "/admin/realms/" + keycloakProperties.getRealm()
                        + "/users/" + userId + "/role-mappings/realm";
                restClient.post()
                        .uri(mappingUrl)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(List.of(roleObj))
                        .retrieve()
                        .toBodilessEntity();
            }
        } catch (HttpClientErrorException.NotFound ignored) {
            log.info("Keycloak realm role '{}' not found; skipping role mapping", roleName);
        } catch (Exception e) {
            log.warn("Could not assign Keycloak role '{}' to user {}: {}", roleName, userId, e.getMessage());
        }
    }
}
