package com.hospital.admin.config;

import com.hospital.admin.entity.DoctorHospital;
import com.hospital.admin.entity.DoctorProfile;
import com.hospital.admin.entity.Hospital;
import com.hospital.admin.entity.HospitalAppointment;
import com.hospital.admin.entity.HospitalPrescription;
import com.hospital.admin.entity.HospitalPrescriptionFile;
import com.hospital.admin.entity.HospitalPrescriptionMedicine;
import com.hospital.admin.enums.DoctorApprovalStatus;
import com.hospital.admin.enums.DoctorHospitalAssociationStatus;
import com.hospital.admin.exception.ResourceNotFoundException;
import com.hospital.admin.repository.DoctorHospitalRepository;
import com.hospital.admin.repository.DoctorProfileRepository;
import com.hospital.admin.repository.HospitalAppointmentRepository;
import com.hospital.admin.repository.HospitalPrescriptionFileRepository;
import com.hospital.admin.repository.HospitalPrescriptionMedicineRepository;
import com.hospital.admin.repository.HospitalPrescriptionRepository;
import com.hospital.admin.repository.HospitalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;

@Component
@Profile("local")
@ConditionalOnProperty(name = "hospital.demo-data.enabled", havingValue = "true")
@RequiredArgsConstructor
public class HospitalClinicalDemoDataInitializer implements CommandLineRunner {

    private final HospitalRepository hospitalRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final DoctorHospitalRepository doctorHospitalRepository;
    private final HospitalAppointmentRepository appointmentRepository;
    private final HospitalPrescriptionRepository prescriptionRepository;
    private final HospitalPrescriptionMedicineRepository medicineRepository;
    private final HospitalPrescriptionFileRepository fileRepository;

    @Value("${hospital.demo-data.hospital-id:}")
    private String hospitalIdValue;

    @Override
    @Transactional
    public void run(String... args) {
        if (!StringUtils.hasText(hospitalIdValue)) {
            throw new IllegalStateException("HOSPITAL_DEMO_DATA_HOSPITAL_ID is required when demo data is enabled");
        }
        Long hospitalId;
        try {
            hospitalId = Long.valueOf(hospitalIdValue.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("HOSPITAL_DEMO_DATA_HOSPITAL_ID must be a numeric hospital ID");
        }

        Hospital hospital = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Configured demo hospital was not found"));
        for (int doctorNumber = 1; doctorNumber <= 3; doctorNumber++) {
            Optional<DoctorHospital> association = seedDoctorAssociation(hospital, doctorNumber);
            if (association.isPresent()) {
                seedAppointmentsAndPrescription(hospital, association.get(), doctorNumber);
            }
        }
    }

    private Optional<DoctorHospital> seedDoctorAssociation(Hospital hospital, int doctorNumber) {
        String registrationId = "HA-DEMO-" + hospital.getId() + "-DOCTOR-" + doctorNumber;
        String doctorName = "Demo Doctor " + doctorNumber;
        String email = "demo.doctor" + doctorNumber + "@example.test";
        Long externalDoctorId = 9_000_000_000L + hospital.getId() * 10 + doctorNumber;
        DoctorProfile profile = doctorProfileRepository.findByRegistrationId(registrationId).orElse(null);
        if (profile == null) {
            profile = doctorProfileRepository.save(DoctorProfile.builder()
                    .registrationId(registrationId)
                    .doctorName(doctorName)
                    .specialisation("Demo Specialty " + doctorNumber)
                    .phone("90000000" + String.format("%02d", doctorNumber))
                    .email(email)
                    .externalDoctorId(externalDoctorId)
                    .approvalStatus(DoctorApprovalStatus.APPROVED)
                    .build());
        } else if (!doctorName.equals(profile.getDoctorName())
                || !email.equals(profile.getEmail())
                || !externalDoctorId.equals(profile.getExternalDoctorId())) {
            return Optional.empty();
        }
        if (profile.getApprovalStatus() != DoctorApprovalStatus.APPROVED) {
            return Optional.empty();
        }

        DoctorProfile selectedProfile = profile;
        DoctorHospital association = doctorHospitalRepository
                .findByHospitalIdAndDoctorProfile_Id(hospital.getId(), selectedProfile.getId())
                .orElseGet(() -> doctorHospitalRepository.save(DoctorHospital.builder()
                        .hospital(hospital)
                        .doctorProfile(selectedProfile)
                        .doctorId(selectedProfile.getExternalDoctorId())
                        .associationStatus(DoctorHospitalAssociationStatus.LINKED)
                        .linkedAt(LocalDateTime.now())
                        .build()));
        return association.getAssociationStatus() == DoctorHospitalAssociationStatus.LINKED
                && externalDoctorId.equals(association.getDoctorId())
                && association.getDoctorId() != null
                ? Optional.of(association)
                : Optional.empty();
    }

    private void seedAppointmentsAndPrescription(Hospital hospital, DoctorHospital association, int doctorNumber) {
        LocalDate today = LocalDate.now();
        for (int appointmentNumber = 1; appointmentNumber <= 2; appointmentNumber++) {
            int currentAppointmentNumber = appointmentNumber;
            String demoKey = "HA-DEMO-" + hospital.getId() + "-APPOINTMENT-" + doctorNumber + "-" + currentAppointmentNumber;
            HospitalAppointment appointment = appointmentRepository.findByDemoKey(demoKey).orElseGet(() ->
                    appointmentRepository.save(HospitalAppointment.builder()
                            .doctorHospital(association)
                            .sourceDoctorId(association.getDoctorId())
                            .userId(9_800_000_000L + hospital.getId() * 100 + doctorNumber * 10 + currentAppointmentNumber)
                            .patientName("Demo Patient " + doctorNumber + "-" + currentAppointmentNumber)
                            .appointmentDate(currentAppointmentNumber == 1 ? today.minusDays(1) : today.plusDays(1))
                            .appointmentTime(LocalTime.of(10 + doctorNumber, 0))
                            .consultationMode(currentAppointmentNumber == 1 ? "OFFLINE" : "ONLINE")
                            .patientNotes("Synthetic local demo record; not clinical advice")
                            .status(currentAppointmentNumber == 1 ? "COMPLETED" : "CONFIRMED")
                            .appointmentType(currentAppointmentNumber == 1 ? "FOLLOW_UP" : "NEW")
                            .demoKey(demoKey)
                            .createdAt(LocalDateTime.now())
                            .build()));

            if (currentAppointmentNumber == 1) {
                seedPrescription(hospital, association, appointment, doctorNumber);
            }
        }
    }

    private void seedPrescription(
            Hospital hospital, DoctorHospital association, HospitalAppointment appointment, int doctorNumber) {
        String demoKey = "HA-DEMO-" + hospital.getId() + "-PRESCRIPTION-" + doctorNumber;
        if (prescriptionRepository.existsByDemoKey(demoKey)) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        HospitalPrescription prescription = prescriptionRepository.save(HospitalPrescription.builder()
                .appointment(appointment)
                .userId(appointment.getUserId())
                .memberName(appointment.getPatientName())
                .reportName("Local Demo Prescription")
                .hospitalName(hospital.getName())
                .recordTypeId(1L)
                .doctorName(association.getDoctorProfile().getDoctorName())
                .testDate(appointment.getAppointmentDate())
                .notes("Synthetic local demo record; not clinical advice")
                .status("ACTIVE")
                .demoKey(demoKey)
                .createdAt(now)
                .build());
        medicineRepository.save(HospitalPrescriptionMedicine.builder()
                .prescription(prescription)
                .medicineName("Demo medicine - not for treatment")
                .frequency("Demo only")
                .dosage("Demo only")
                .durationDays(1)
                .medicationForm("Demo")
                .sequence(1)
                .build());
        fileRepository.save(HospitalPrescriptionFile.builder()
                .prescription(prescription)
                .fileName("demo-prescription.pdf")
                .fileType("application/pdf")
                .fileSize(0L)
                .filePath("demo-only/no-file.pdf")
                .build());
    }
}