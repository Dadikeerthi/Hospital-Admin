package com.hospital.admin.db;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertTrue;

class HospitalClinicalMigrationTest {

    @Test
    void normalizesAssociationKeyTypesBeforeCreatingAppointmentForeignKey() throws IOException {
        String migration;
        try (var input = new ClassPathResource(
                "db/migration/V19__create_hospital_consultation_and_prescription_tables.sql").getInputStream()) {
            migration = new String(input.readAllBytes(), StandardCharsets.UTF_8).toLowerCase();
        }

        int normalizationIndex = migration.indexOf("modify column id bigint not null auto_increment");
        int appointmentTableIndex = migration.indexOf("create table hospital_appointments");
        assertTrue(normalizationIndex >= 0);
        assertTrue(migration.contains("modify column doctor_id bigint null"));
        assertTrue(normalizationIndex < appointmentTableIndex);
        assertTrue(migration.contains(
                "foreign key (doctor_hospital_id, source_doctor_id) references doctor_hospital(id, doctor_id)"));
        assertTrue(migration.contains("information_schema.statistics"));
    }
}