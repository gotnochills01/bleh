-- Nullable so pre-existing records remain valid and are not rewritten.
ALTER TABLE periods ADD COLUMN client_record_id VARCHAR(36) NULL;
ALTER TABLE periods ADD UNIQUE KEY uq_period_user_client_record (user_id, client_record_id);
ALTER TABLE moods ADD COLUMN client_record_id VARCHAR(36) NULL;
ALTER TABLE moods ADD UNIQUE KEY uq_mood_user_client_record (user_id, client_record_id);
