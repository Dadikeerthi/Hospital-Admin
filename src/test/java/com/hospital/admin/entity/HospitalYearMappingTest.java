package com.hospital.admin.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class HospitalYearMappingTest {

    @Test
    void mapsEstablishmentYearToAnIntegerColumn() throws NoSuchFieldException {
        var field = Hospital.class.getDeclaredField("yearOfEstablishment");
        Column column = field.getAnnotation(Column.class);
        Convert convert = field.getAnnotation(Convert.class);

        assertEquals(Integer.class, field.getType());
        assertEquals("year_of_establishment", column.name());
        assertNull(convert);
    }
}