-- Add nullable local source IDs and per-user unique keys so Android offline
-- sync can be retried safely. Existing rows remain untouched; NULL keys are
-- allowed for server-created records. Review and apply only after approval.
USE mahila_db;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='periods' AND column_name='source_local_id')=0, 'ALTER TABLE periods ADD COLUMN source_local_id BIGINT NULL', 'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='periods' AND index_name='uk_period_user_source_local')=0, 'CREATE UNIQUE INDEX uk_period_user_source_local ON periods (user_id, source_local_id)', 'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='symptoms' AND column_name='source_local_id')=0, 'ALTER TABLE symptoms ADD COLUMN source_local_id BIGINT NULL', 'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='symptoms' AND index_name='uk_symptom_user_source_local')=0, 'CREATE UNIQUE INDEX uk_symptom_user_source_local ON symptoms (user_id, source_local_id)', 'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='contacts' AND column_name='source_local_id')=0, 'ALTER TABLE contacts ADD COLUMN source_local_id BIGINT NULL', 'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='contacts' AND index_name='uk_contact_user_source_local')=0, 'CREATE UNIQUE INDEX uk_contact_user_source_local ON contacts (user_id, source_local_id)', 'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='moods' AND column_name='source_local_id')=0, 'ALTER TABLE moods ADD COLUMN source_local_id BIGINT NULL', 'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='moods' AND index_name='uk_mood_user_source_local')=0, 'CREATE UNIQUE INDEX uk_mood_user_source_local ON moods (user_id, source_local_id)', 'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
