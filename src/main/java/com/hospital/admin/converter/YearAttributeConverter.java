package com.hospital.admin.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.sql.Date;
import java.time.LocalDate;

/**
 * Converts an {@code Integer} representing a year to a {@code java.sql.Date}
 * (January 1st of that year) for persistence, and back again.
 * This converter is not auto‑applied; it must be referenced explicitly with
 * {@code @Convert(converter = YearAttributeConverter.class)} on the entity field.
 */
@Converter(autoApply = false)
public class YearAttributeConverter implements AttributeConverter<Integer, Date> {

    @Override
    public Date convertToDatabaseColumn(Integer year) {
        if (year == null) {
            return null;
        }
        // Create a LocalDate representing January 1st of the given year
        LocalDate date = LocalDate.of(year, 1, 1);
        return Date.valueOf(date);
    }

    @Override
    public Integer convertToEntityAttribute(Date date) {
        if (date == null) {
            return null;
        }
        // Extract the year component from the SQL Date
        LocalDate localDate = date.toLocalDate();
        return localDate.getYear();
    }
}
