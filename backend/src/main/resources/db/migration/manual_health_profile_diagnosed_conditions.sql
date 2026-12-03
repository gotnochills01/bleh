-- Add the current HealthProfile field without changing existing profile values.
-- Review and apply manually to mahila_db. Safe to rerun on MySQL 8.0+.
SET @diagnosed_conditions_column_exists = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'health_profile'
      AND column_name = 'diagnosed_conditions'
);

SET @diagnosed_conditions_ddl = IF(
    @diagnosed_conditions_column_exists = 0,
    'ALTER TABLE health_profile ADD COLUMN diagnosed_conditions TEXT NULL',
    'SELECT 1'
);

PREPARE diagnosed_conditions_statement FROM @diagnosed_conditions_ddl;
EXECUTE diagnosed_conditions_statement;
DEALLOCATE PREPARE diagnosed_conditions_statement;
