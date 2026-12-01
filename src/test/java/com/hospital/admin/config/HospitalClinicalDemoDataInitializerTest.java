package com.hospital.admin.config;

import com.hospital.admin.entity.DoctorHospital;
import com.hospital.admin.entity.DoctorProfile;
import com.hospital.admin.entity.Hospital;
import com.hospital.admin.entity.HospitalAppointment;
import com.hospital.admin.entity.HospitalPrescription;
import com.hospital.admin.entity.HospitalPrescriptionFile;
import com.hospital.admin.entity.HospitalPrescriptionMedicine;
import com.hospital.admin.repository.DoctorHospitalRepository;
import com.hospital.admin.repository.DoctorProfileRepository;
import com.hospital.admin.repository.HospitalAppointmentRepository;
import com.hospital.admin.repository.HospitalPrescriptionFileRepository;
import com.hospital.admin.repository.HospitalPrescriptionMedicineRepository;
import com.hospital.admin.repository.HospitalPrescriptionRepository;
import com.hospital.admin.repository.HospitalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HospitalClinicalDemoDataInitializerTest {

    private static final Long HOSPITAL_ID = 5L;

    @Mock
    private HospitalRepository hospitalRepository;
    @Mock
    private DoctorProfileRepository doctorProfileRepository;
    @Mock
    private DoctorHospitalRepository doctorHospitalRepository;
    @Mock
    private HospitalAppointmentRepository appointmentRepository;
    @Mock
    private HospitalPrescriptionRepository prescriptionRepository;
    @Mock
    private HospitalPrescriptionMedicineRepository medicineRepository;
    @Mock
    private HospitalPrescriptionFileRepository fileRepository;
    @InjectMocks
    private HospitalClinicalDemoDataInitializer initializer;

    private final Map<String, DoctorProfile> profiles = new HashMap<>();
    private final Map<Long, DoctorHospital> associations = new HashMap<>();
    private final Map<String, HospitalAppointment> appointments = new HashMap<>();
    private final Map<String, HospitalPrescription> prescriptions = new HashMap<>();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(initializer, "hospitalIdValue", HOSPITAL_ID.toString());
        when(hospitalRepository.findById(HOSPITAL_ID)).thenReturn(Optional.of(Hospital.builder()
                .id(HOSPITAL_ID)
                .name("Local Demo Hospital")
                .build()));
        when(doctorProfileRepository.findByRegistrationId(anyString()))
                .thenAnswer(invocation -> Optional.ofNullable(profiles.get(invocation.getArgument(0))));
        AtomicLong profileId = new AtomicLong();
        when(doctorProfileRepository.save(any(DoctorProfile.class))).thenAnswer(invocation -> {
            DoctorProfile profile = invocation.getArgument(0);
            profile.setId(profileId.incrementAndGet());
            profiles.put(profile.getRegistrationId(), profile);
            return profile;
        });
        when(doctorHospitalRepository.findByHospitalIdAndDoctorProfile_Id(any(), any()))
                .thenAnswer(invocation -> Optional.ofNullable(associations.get(invocation.getArgument(1))));
        AtomicLong associationId = new AtomicLong();
        when(doctorHospitalRepository.save(any(DoctorHospital.class))).thenAnswer(invocation -> {
            DoctorHospital association = invocation.getArgument(0);
            association.setId(associationId.incrementAndGet());
            associations.put(association.getDoctorProfile().getId(), association);
            return association;
        });
        when(appointmentRepository.findByDemoKey(anyString()))
                .thenAnswer(invocation -> Optional.ofNullable(appointments.get(invocation.getArgument(0))));
        AtomicLong appointmentId = new AtomicLong();
        when(appointmentRepository.save(any(HospitalAppointment.class))).thenAnswer(invocation -> {
            HospitalAppointment appointment = invocation.getArgument(0);
            appointment.setId(appointmentId.incrementAndGet());
            appointments.put(appointment.getDemoKey(), appointment);
            return appointment;
        });
        when(prescriptionRepository.existsByDemoKey(anyString()))
                .thenAnswer(invocation -> prescriptions.containsKey(invocation.getArgument(0)));
        AtomicLong prescriptionId = new AtomicLong();
        when(prescriptionRepository.save(any(HospitalPrescription.class))).thenAnswer(invocation -> {
            HospitalPrescription prescription = invocation.getArgument(0);
            prescription.setId(prescriptionId.incrementAndGet());
            prescriptions.put(prescription.getDemoKey(), prescription);
            return prescription;
        });
        when(medicineRepository.save(any(HospitalPrescriptionMedicine.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(fileRepository.save(any(HospitalPrescriptionFile.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void seedsThreeDoctorsSixAppointmentsAndThreePrescriptionsIdempotently() throws Exception {
        initializer.run();
        initializer.run();

        verify(doctorProfileRepository, times(3)).save(any(DoctorProfile.class));
        verify(doctorHospitalRepository, times(3)).save(any(DoctorHospital.class));
        verify(appointmentRepository, times(6)).save(any(HospitalAppointment.class));
        verify(prescriptionRepository, times(3)).save(any(HospitalPrescription.class));
        verify(medicineRepository, times(3)).save(any(HospitalPrescriptionMedicine.class));
        verify(fileRepository, times(3)).save(any(HospitalPrescriptionFile.class));
    }
}