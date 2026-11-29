-- Convert legacy date values to their year and standardize the column type.
SET @year_column_type = (
    SELECT DATA_TYPE
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'hospital'
      AND COLUMN_NAME = 'year_of_establishment'
);

SET @year_update_expression = IF(
    @year_column_type IN ('date', 'datetime', 'timestamp'),
    'YEAR(year_of_establishment)',
    'year_of_establishment'
);

ALTER TABLE hospital
    ADD COLUMN year_of_establishment_migration INT NULL;

SET @year_update_sql = CONCAT(
    'UPDATE hospital SET year_of_establishment_migration = ',
    @year_update_expression
);

PREPARE update_hospital_year FROM @year_update_sql;
EXECUTE update_hospital_year;
DEALLOCATE PREPARE update_hospital_year;

ALTER TABLE hospital
    MODIFY COLUMN year_of_establishment INT NOT NULL;

UPDATE hospital
SET year_of_establishment = year_of_establishment_migration;

ALTER TABLE hospital
    DROP COLUMN year_of_establishment_migration;