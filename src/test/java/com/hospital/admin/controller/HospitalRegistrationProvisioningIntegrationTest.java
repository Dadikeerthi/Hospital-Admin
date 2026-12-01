package com.hospital.admin.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.hospital.admin.config.KeycloakProperties;
import com.hospital.admin.dto.HospitalAddressRequest;
import com.hospital.admin.dto.HospitalAdminRequest;
import com.hospital.admin.dto.HospitalContactRequest;
import com.hospital.admin.dto.HospitalDetailsRequest;
import com.hospital.admin.dto.HospitalLicenseRequest;
import com.hospital.admin.dto.HospitalRegistrationRequest;
import com.hospital.admin.entity.Employee;
import com.hospital.admin.entity.Hospital;
import com.hospital.admin.entity.Role;
import com.hospital.admin.entity.HospitalType;
import com.hospital.admin.enums.RoleCodes;
import com.hospital.admin.exception.GlobalExceptionHandler;
import com.hospital.admin.repository.AuditLogRepository;
import com.hospital.admin.repository.EmployeeRepository;
import com.hospital.admin.repository.HospitalAddressRepository;
import com.hospital.admin.repository.HospitalAdminRepository;
import com.hospital.admin.repository.HospitalContactRepository;
import com.hospital.admin.repository.HospitalLicenseRepository;
import com.hospital.admin.repository.HospitalRepository;
import com.hospital.admin.repository.HospitalStatutoryRepository;
import com.hospital.admin.repository.HospitalTypeRepository;
import com.hospital.admin.repository.RoleRepository;
import com.hospital.admin.service.HospitalLicenseStorageService;
import com.hospital.admin.service.HospitalRegistrationService;
import com.hospital.admin.service.KeycloakClientService;
import com.hospital.admin.service.impl.HospitalRegistrationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class HospitalRegistrationProvisioningIntegrationTest {

    private static final Long HOSPITAL_TYPE_ID = 4L;
    private static final String KEYCLOAK_SUBJECT = "confirmed-keycloak-subject";
    private static final String ADMIN_EMAIL = "admin@example.test";
    private static final String ADMIN_PASSWORD = "registration-password";
    private static final String BASE_URL = "http://keycloak.example.test";
    private static final String USERS_URL = BASE_URL + "/admin/realms/activelife-test/users";
    private static final String USER_URL = USERS_URL + "/" + KEYCLOAK_SUBJECT;
    private static final String ROLE_URL = BASE_URL + "/admin/realms/activelife-test/roles/HOSPITAL_ADMIN";
    private static final String ROLE_MAPPING_URL = USER_URL + "/role-mappings/realm";

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private final HospitalRepository hospitalRepository = mock(HospitalRepository.class);
    private final HospitalTypeRepository hospitalTypeRepository = mock(HospitalTypeRepository.class);
    private final HospitalAddressRepository addressRepository = mock(HospitalAddressRepository.class);
    private final HospitalContactRepository contactRepository = mock(HospitalContactRepository.class);
    private final HospitalStatutoryRepository statutoryRepository = mock(HospitalStatutoryRepository.class);
    private final HospitalLicenseRepository licenseRepository = mock(HospitalLicenseRepository.class);
    private final EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
    private final HospitalAdminRepository adminRepository = mock(HospitalAdminRepository.class);
    private final AuditLogRepository auditLogRepository = mock(AuditLogRepository.class);
    private final RoleRepository roleRepository = mock(RoleRepository.class);
    private final HospitalLicenseStorageService licenseStorageService = mock(HospitalLicenseStorageService.class);

    private MockRestServiceServer keycloakServer;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        KeycloakProperties properties = new KeycloakProperties();
        properties.setServerUrl(BASE_URL);
        properties.setRealm("activelife-test");
        properties.getAdmin().setClientId("admin-cli");
        properties.getAdmin().setUsername("admin-user");
        properties.getAdmin().setPassword("admin-password");

        RestClient.Builder restClientBuilder = RestClient.builder();
        keycloakServer = MockRestServiceServer.bindTo(restClientBuilder).build();
        KeycloakClientService keycloakClientService = new KeycloakClientService(properties, restClientBuilder.build());
        HospitalRegistrationService registrationService = new HospitalRegistrationServiceImpl(
                hospitalRepository,
                hospitalTypeRepository,
                addressRepository,
                contactRepository,
                statutoryRepository,
                licenseRepository,
                employeeRepository,
                adminRepository,
                auditLogRepository,
                roleRepository,
                keycloakClientService);
        HospitalRegistrationController controller = new HospitalRegistrationController(
                registrationService, licenseStorageService, hospitalTypeRepository);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        when(licenseStorageService.storeLicense(any(MultipartFile.class))).thenReturn("license-file-path");
        when(hospitalTypeRepository.existsById(HOSPITAL_TYPE_ID)).thenReturn(true);
        when(hospitalTypeRepository.getReferenceById(HOSPITAL_TYPE_ID)).thenReturn(new HospitalType());
        when(hospitalRepository.existsByRegistrationNumber(anyString())).thenReturn(false);
        when(contactRepository.existsByPrimaryPhone(anyString())).thenReturn(false);
        when(contactRepository.existsByEmail(anyString())).thenReturn(false);
        when(employeeRepository.existsByEmployeeCode(anyString())).thenReturn(false);
        when(employeeRepository.existsByPhone(anyString())).thenReturn(false);
        when(employeeRepository.existsByEmail(anyString())).thenReturn(false);
        when(licenseRepository.existsByLicenseNumber(anyString())).thenReturn(false);
        when(roleRepository.findByCodeAndEnabledTrue(RoleCodes.HOSPITAL_ADMIN)).thenReturn(Optional.of(Role.builder()
                .id(1L)
                .code(RoleCodes.HOSPITAL_ADMIN)
                .name("Hospital Admin")
                .enabled(true)
                .build()));
        when(hospitalRepository.save(any(Hospital.class))).thenAnswer(invocation -> {
            Hospital hospital = invocation.getArgument(0);
            hospital.setId(52L);
            return hospital;
        });
        when(employeeRepository.save(any(Employee.class))).thenAnswer(invocation -> {
            Employee employee = invocation.getArgument(0);
            employee.setId(17L);
            return employee;
        });
    }

    @Test
    void returnsCreatedOnlyAfterKeycloakSubjectAndRequiredRoleAreVerified() throws Exception {
        expectUserCreation();
        expectRoleAssignment();

        mockMvc.perform(registrationRequest())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hospitalId").value(52))
                .andExpect(jsonPath("$.hospitalName").value("Example Hospital"));

        keycloakServer.verify();
        ArgumentCaptor<Employee> employeeCaptor = ArgumentCaptor.forClass(Employee.class);
        verify(employeeRepository).save(employeeCaptor.capture());
        assertEquals(KEYCLOAK_SUBJECT, employeeCaptor.getValue().getKeycloakUserId());
        assertEquals(RoleCodes.HOSPITAL_ADMIN, employeeCaptor.getValue().getRoles().iterator().next().getCode());
        verify(licenseStorageService, never()).deleteLicense(anyString());
    }

    @Test
    void returnsSanitizedFailureAndDoesNotPersistWhenRequiredRoleIsMissing() throws Exception {
        expectUserCreation();
        keycloakServer.expect(requestTo(ROLE_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        expectUserCleanup();

        mockMvc.perform(registrationRequest())
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message")
                        .value("Required Keycloak realm role 'HOSPITAL_ADMIN' is not configured"));

        keycloakServer.verify();
        verify(hospitalRepository, never()).save(any(Hospital.class));
        verify(employeeRepository, never()).save(any(Employee.class));
        verify(licenseStorageService).deleteLicense("license-file-path");
    }

    private org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder registrationRequest()
            throws Exception {
        MockMultipartFile requestPart = new MockMultipartFile(
                "request", "", MediaType.APPLICATION_JSON_VALUE, objectMapper.writeValueAsBytes(validRequest()));
        MockMultipartFile licensePart = new MockMultipartFile(
                "licenseDocument", "license.pdf", MediaType.APPLICATION_PDF_VALUE, new byte[]{1, 2, 3});
        return multipart("/api/v1/hospital-admin/registrations/add")
                .file(requestPart)
                .file(licensePart);
    }

    private void expectUserCreation() {
        keycloakServer.expect(requestTo(BASE_URL + "/realms/master/protocol/openid-connect/token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {"access_token":"admin-access-token"}
                        """, MediaType.APPLICATION_JSON));
        keycloakServer.expect(requestTo(USERS_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"username":"admin@example.test","email":"admin@example.test","credentials":[{"type":"password","value":"registration-password","temporary":false}]}
                        """))
                .andRespond(withStatus(HttpStatus.CREATED).header("Location", USER_URL));
        keycloakServer.expect(requestTo(USER_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id":"confirmed-keycloak-subject","username":"admin@example.test"}
                        """, MediaType.APPLICATION_JSON));
    }

    private void expectRoleAssignment() {
        keycloakServer.expect(requestTo(ROLE_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id":"hospital-admin-role-id","name":"HOSPITAL_ADMIN"}
                        """, MediaType.APPLICATION_JSON));
        keycloakServer.expect(requestTo(ROLE_MAPPING_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));
        keycloakServer.expect(requestTo(ROLE_MAPPING_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        [{"id":"hospital-admin-role-id","name":"HOSPITAL_ADMIN"}]
                        """, MediaType.APPLICATION_JSON));
    }

    private void expectUserCleanup() {
        keycloakServer.expect(requestTo(USER_URL))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));
    }

    private HospitalRegistrationRequest validRequest() {
        return HospitalRegistrationRequest.builder()
                .hospitalDetails(HospitalDetailsRequest.builder()
                        .name("Example Hospital")
                        .registrationNumber("REG-52")
                        .typeId(HOSPITAL_TYPE_ID)
                        .yearOfEstablishment(2001)
                        .build())
                .address(HospitalAddressRequest.builder()
                        .line1("1 Main Street")
                        .city("Example City")
                        .district("Example District")
                        .state("Example State")
                        .country("Example Country")
                        .postalCode("123456")
                        .build())
                .contact(HospitalContactRequest.builder()
                        .primaryPhone("1234567890")
                        .email("contact@example.test")
                        .build())
                .license(HospitalLicenseRequest.builder()
                        .licenseNumber("LIC-52")
                        .validFrom(LocalDate.now().minusDays(1))
                        .validTo(LocalDate.now().plusDays(30))
                        .build())
                .admin(HospitalAdminRequest.builder()
                        .employeeCode("EMP-17")
                        .name("Hospital Admin")
                        .phone("1234567891")
                        .email(ADMIN_EMAIL)
                        .designation("Administrator")
                        .password(ADMIN_PASSWORD)
                        .confirmPassword(ADMIN_PASSWORD)
                        .build())
                .termsAccepted(true)
                .build();
    }
}