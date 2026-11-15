-- Apply once to existing MySQL databases before deploying the matching backend.
-- Existing health profiles are preserved; the field is nullable for users who have not entered it.
ALTER TABLE health_profile ADD COLUMN diagnosed_conditions TEXT NULL;
