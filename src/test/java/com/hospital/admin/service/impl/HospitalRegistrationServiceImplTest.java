package com.hospital.admin.service.impl;

import com.hospital.admin.dto.HospitalAddressRequest;
import com.hospital.admin.dto.HospitalAdminRequest;
import com.hospital.admin.dto.HospitalContactRequest;
import com.hospital.admin.dto.HospitalDetailsRequest;
import com.hospital.admin.dto.HospitalLicenseRequest;
import com.hospital.admin.dto.HospitalRegistrationRequest;
import com.hospital.admin.entity.Employee;
import com.hospital.admin.entity.Hospital;
import com.hospital.admin.entity.HospitalType;
import com.hospital.admin.entity.Role;
import com.hospital.admin.exception.KeycloakProvisioningException;
import com.hospital.admin.enums.RoleCodes;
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
import com.hospital.admin.service.KeycloakClientService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HospitalRegistrationServiceImplTest {

    private static final Long HOSPITAL_TYPE_ID = 4L;
    private static final String KEYCLOAK_SUBJECT = "confirmed-keycloak-subject";
    private static final String ADMIN_EMAIL = "admin@example.test";
    private static final String ADMIN_PASSWORD = "registration-password";

    @Mock
    private HospitalRepository hospitalRepository;
    @Mock
    private HospitalTypeRepository hospitalTypeRepository;
    @Mock
    private HospitalAddressRepository addressRepository;
    @Mock
    private HospitalContactRepository contactRepository;
    @Mock
    private HospitalStatutoryRepository statutoryRepository;
    @Mock
    private HospitalLicenseRepository licenseRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private HospitalAdminRepository adminRepository;
    @Mock
    private AuditLogRepository auditLogRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private KeycloakClientService keycloakClientService;

    @InjectMocks
    private HospitalRegistrationServiceImpl registrationService;

    @BeforeEach
    void setUp() {
        when(hospitalTypeRepository.existsById(HOSPITAL_TYPE_ID)).thenReturn(true);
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
    }

    @Test
    void storesTheExactConfirmedKeycloakSubjectOnSuccessfulRegistration() {
        stubHospitalPersistence();
        stubEmployeePersistence();
        when(keycloakClientService.createHospitalAdminUser(
                ADMIN_EMAIL, "Hospital Admin", ADMIN_PASSWORD, "HOSPITAL_ADMIN"))
                .thenReturn(KEYCLOAK_SUBJECT);

        var response = registrationService.register(validRequest(), "license-file-path");

        assertEquals(52L, response.getHospitalId());
        assertEquals("Hospital registered successfully", response.getRegistrationMessage());
        ArgumentCaptor<Employee> employeeCaptor = ArgumentCaptor.forClass(Employee.class);
        verify(employeeRepository).save(employeeCaptor.capture());
        assertEquals(KEYCLOAK_SUBJECT, employeeCaptor.getValue().getKeycloakUserId());
        assertEquals(Set.of(RoleCodes.HOSPITAL_ADMIN), employeeCaptor.getValue().getRoles().stream()
                .map(Role::getCode)
                .collect(java.util.stream.Collectors.toSet()));
        verify(keycloakClientService).createHospitalAdminUser(
                ADMIN_EMAIL, "Hospital Admin", ADMIN_PASSWORD, "HOSPITAL_ADMIN");
    }

    @Test
    void doesNotPersistRegistrationWhenKeycloakProvisioningFails() {
        when(keycloakClientService.createHospitalAdminUser(
                ADMIN_EMAIL, "Hospital Admin", ADMIN_PASSWORD, "HOSPITAL_ADMIN"))
                .thenThrow(new KeycloakProvisioningException(
                        "Required Keycloak realm role 'HOSPITAL_ADMIN' is not configured"));

        assertThrows(KeycloakProvisioningException.class,
                () -> registrationService.register(validRequest(), "license-file-path"));

        verify(hospitalRepository, never()).save(any(Hospital.class));
        verify(employeeRepository, never()).save(any(Employee.class));
        verify(keycloakClientService, never()).deleteUser(anyString());
    }

    @Test
    void deletesProvisionedKeycloakUserWhenDatabasePersistenceFails() {
        stubHospitalPersistence();
        when(keycloakClientService.createHospitalAdminUser(
                ADMIN_EMAIL, "Hospital Admin", ADMIN_PASSWORD, "HOSPITAL_ADMIN"))
                .thenReturn(KEYCLOAK_SUBJECT);
        when(addressRepository.save(any())).thenThrow(new IllegalStateException("database unavailable"));

        assertThrows(IllegalStateException.class,
                () -> registrationService.register(validRequest(), "license-file-path"));

        verify(keycloakClientService).deleteUser(KEYCLOAK_SUBJECT);
        verify(employeeRepository, never()).save(any(Employee.class));
    }

    @Test
    void deletesProvisionedKeycloakUserAfterTransactionRollback() {
        TransactionSynchronizationManager.initSynchronization();
        try {
            stubHospitalPersistence();
            when(keycloakClientService.createHospitalAdminUser(
                    ADMIN_EMAIL, "Hospital Admin", ADMIN_PASSWORD, "HOSPITAL_ADMIN"))
                    .thenReturn(KEYCLOAK_SUBJECT);
            when(addressRepository.save(any())).thenThrow(new IllegalStateException("database unavailable"));

            assertThrows(IllegalStateException.class,
                    () -> registrationService.register(validRequest(), "license-file-path"));
            verify(keycloakClientService, never()).deleteUser(anyString());

            TransactionSynchronizationManager.getSynchronizations().forEach(synchronization ->
                    synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

            verify(keycloakClientService).deleteUser(KEYCLOAK_SUBJECT);
        } finally {
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.clearSynchronization();
            }
        }
    }

    private void stubHospitalPersistence() {
        when(hospitalTypeRepository.getReferenceById(HOSPITAL_TYPE_ID)).thenReturn(new HospitalType());
        when(hospitalRepository.save(any(Hospital.class))).thenAnswer(invocation -> {
            Hospital hospital = invocation.getArgument(0);
            hospital.setId(52L);
            return hospital;
        });
    }

    private void stubEmployeePersistence() {
        when(employeeRepository.save(any(Employee.class))).thenAnswer(invocation -> {
            Employee employee = invocation.getArgument(0);
            employee.setId(17L);
            return employee;
        });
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