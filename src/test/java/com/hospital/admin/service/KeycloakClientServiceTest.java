package com.hospital.admin.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.hospital.admin.config.KeycloakProperties;
import com.hospital.admin.exception.AuthenticationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class KeycloakClientServiceTest {

    private static final String USERNAME = "sensitive-user";
    private static final String PASSWORD = "sensitive-password";
    private static final String CLIENT_SECRET = "sensitive-client-secret";
    private static final String ADMIN_TOKEN_URL =
            "http://keycloak.example.test/realms/master/protocol/openid-connect/token";
    private static final String USERS_URL =
            "http://keycloak.example.test/admin/realms/activelife-test/users";
    private static final String USER_ID = "created-subject-123";
    private static final String USER_URL = USERS_URL + "/" + USER_ID;
    private static final String ROLE_URL =
            "http://keycloak.example.test/admin/realms/activelife-test/roles/HOSPITAL_ADMIN";
    private static final String ROLE_MAPPING_URL = USER_URL + "/role-mappings/realm";

    private MockRestServiceServer mockServer;
    private KeycloakClientService keycloakClientService;
    private ListAppender<ILoggingEvent> logAppender;

    @BeforeEach
    void setUp() {
        KeycloakProperties properties = new KeycloakProperties();
        properties.setServerUrl("http://keycloak.example.test");
        properties.setRealm("activelife-test");
        properties.setClientId("hospital-admin");
        properties.setClientSecret(CLIENT_SECRET);
        properties.getAdmin().setClientId("admin-cli");
        properties.getAdmin().setUsername("admin-user");
        properties.getAdmin().setPassword("admin-password");

        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();
        keycloakClientService = new KeycloakClientService(properties, builder.build());

        Logger logger = (Logger) LoggerFactory.getLogger(KeycloakClientService.class);
        logAppender = new ListAppender<>();
        logAppender.start();
        logger.addAppender(logAppender);
    }

    @AfterEach
    void tearDown() {
        Logger logger = (Logger) LoggerFactory.getLogger(KeycloakClientService.class);
        logger.detachAppender(logAppender);
        logAppender.stop();
    }

    @Test
    void logsOnlyStatusAndAllowListedOauthErrorCodeOnTokenFailure() {
        mockServer.expect(requestTo("http://keycloak.example.test/realms/activelife-test/protocol/openid-connect/token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"error":"invalid_grant","error_description":"sensitive-user sensitive-password sensitive-client-secret"}
                                """));

        assertThrows(AuthenticationException.class,
                () -> keycloakClientService.login(USERNAME, PASSWORD));
        mockServer.verify();

        String messages = capturedMessages();
        assertTrue(messages.contains("stage=KEYCLOAK_TOKEN_REQUEST_FAILED status=401 error=invalid_grant"));
        assertTrue(!messages.contains(USERNAME));
        assertTrue(!messages.contains(PASSWORD));
        assertTrue(!messages.contains(CLIENT_SECRET));
        assertTrue(!messages.contains("error_description"));
    }

    @Test
    void replacesUnknownOauthErrorValuesWithUnknown() {
        mockServer.expect(requestTo("http://keycloak.example.test/realms/activelife-test/protocol/openid-connect/token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"error":"invalid_grant sensitive-password","error_description":"details omitted"}
                                """));

        assertThrows(AuthenticationException.class,
                () -> keycloakClientService.login(USERNAME, PASSWORD));
        mockServer.verify();

        String messages = capturedMessages();
        assertTrue(messages.contains("stage=KEYCLOAK_TOKEN_REQUEST_FAILED status=400 error=unknown"));
        assertTrue(!messages.contains("invalid_grant sensitive-password"));
        assertTrue(!messages.contains("details omitted"));
        assertTrue(!messages.contains(PASSWORD));
    }

    @Test
    void createsUserOnlyAfterConfirmingRequiredRoleAndReturnsExactSubject() {
        expectAdminToken();
        expectUserCreated();
        expectUserIdVerified();
        expectRoleLookup();
        expectRoleMapping();
        expectRoleMappingVerified();

        String createdUserId = keycloakClientService.createHospitalAdminUser(
                USERNAME, "Hospital Admin", PASSWORD, "HOSPITAL_ADMIN");

        assertEquals(USER_ID, createdUserId);
        mockServer.verify();
    }

    @Test
    void failsAndCleansUpCreatedUserWhenRequiredRoleDoesNotExist() {
        expectAdminToken();
        expectUserCreated();
        expectUserIdVerified();
        mockServer.expect(requestTo(ROLE_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        expectUserCleanup();

        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> keycloakClientService.createHospitalAdminUser(
                        USERNAME, "Hospital Admin", PASSWORD, "HOSPITAL_ADMIN"));

        assertEquals("Required Keycloak realm role 'HOSPITAL_ADMIN' is not configured", exception.getMessage());
        mockServer.verify();
    }

    @Test
    void failsAndCleansUpCreatedUserWhenRoleAssignmentIsRejected() {
        expectAdminToken();
        expectUserCreated();
        expectUserIdVerified();
        expectRoleLookup();
        mockServer.expect(requestTo(ROLE_MAPPING_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));
        expectUserCleanup();

        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> keycloakClientService.createHospitalAdminUser(
                        USERNAME, "Hospital Admin", PASSWORD, "HOSPITAL_ADMIN"));

        assertEquals("Failed to assign required Keycloak realm role 'HOSPITAL_ADMIN'", exception.getMessage());
        mockServer.verify();
    }

    @Test
    void failsAndCleansUpCreatedUserWhenKeycloakDoesNotConfirmTheCreatedId() {
        expectAdminToken();
        expectUserCreated();
        mockServer.expect(requestTo(USER_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id":"different-subject","username":"sensitive-user"}
                        """, MediaType.APPLICATION_JSON));
        expectUserCleanup();

        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> keycloakClientService.createHospitalAdminUser(
                        USERNAME, "Hospital Admin", PASSWORD, "HOSPITAL_ADMIN"));

        assertEquals("Keycloak did not confirm the created Hospital Admin ID", exception.getMessage());
        mockServer.verify();
    }

    @Test
    void failsAndCleansUpCreatedUserWhenRoleMappingIsNotPresentAfterAssignment() {
        expectAdminToken();
        expectUserCreated();
        expectUserIdVerified();
        expectRoleLookup();
        expectRoleMapping();
        mockServer.expect(requestTo(ROLE_MAPPING_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
        expectUserCleanup();

        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> keycloakClientService.createHospitalAdminUser(
                        USERNAME, "Hospital Admin", PASSWORD, "HOSPITAL_ADMIN"));

        assertEquals("Could not verify assignment of required Keycloak realm role 'HOSPITAL_ADMIN'",
                exception.getMessage());
        mockServer.verify();
    }

    private void expectAdminToken() {
        mockServer.expect(requestTo(ADMIN_TOKEN_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {"access_token":"admin-access-token"}
                        """, MediaType.APPLICATION_JSON));
    }

    private void expectUserCreated() {
        mockServer.expect(requestTo(USERS_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"username":"sensitive-user","email":"sensitive-user","credentials":[{"type":"password","value":"sensitive-password","temporary":false}]}
                        """))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .header("Location", USERS_URL + "/" + USER_ID));
    }

    private void expectUserIdVerified() {
        mockServer.expect(requestTo(USER_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id":"created-subject-123","username":"sensitive-user"}
                        """, MediaType.APPLICATION_JSON));
    }

    private void expectRoleLookup() {
        mockServer.expect(requestTo(ROLE_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id":"hospital-admin-role-id","name":"HOSPITAL_ADMIN"}
                        """, MediaType.APPLICATION_JSON));
    }

    private void expectRoleMapping() {
        mockServer.expect(requestTo(ROLE_MAPPING_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        [{"id":"hospital-admin-role-id","name":"HOSPITAL_ADMIN"}]
                        """))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));
    }

    private void expectRoleMappingVerified() {
        mockServer.expect(requestTo(ROLE_MAPPING_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        [{"id":"hospital-admin-role-id","name":"HOSPITAL_ADMIN"}]
                        """, MediaType.APPLICATION_JSON));
    }

    private void expectUserCleanup() {
        mockServer.expect(requestTo(URI.create(USER_URL)))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));
    }

    private String capturedMessages() {
        return logAppender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", (left, right) -> left + right + "\n");
    }
}