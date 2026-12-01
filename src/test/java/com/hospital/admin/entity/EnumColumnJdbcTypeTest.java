package com.hospital.admin.entity;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class EnumColumnJdbcTypeTest {

    @Test
    void enumColumnsBackedByVarcharUseVarcharJdbcType() throws NoSuchFieldException {
        assertVarcharJdbcType(DoctorProfile.class, "approvalStatus");
        assertVarcharJdbcType(DoctorHospital.class, "associationStatus");
        assertVarcharJdbcType(Hospital.class, "operationalStatus");
        assertVarcharJdbcType(Hospital.class, "accessRestriction");
    }

    private void assertVarcharJdbcType(Class<?> entityType, String fieldName) throws NoSuchFieldException {
        Field field = entityType.getDeclaredField(fieldName);
        JdbcTypeCode jdbcTypeCode = field.getAnnotation(JdbcTypeCode.class);

        assertNotNull(jdbcTypeCode, entityType.getSimpleName() + "." + fieldName + " must declare its JDBC type");
        assertEquals(SqlTypes.VARCHAR, jdbcTypeCode.value());
    }
}