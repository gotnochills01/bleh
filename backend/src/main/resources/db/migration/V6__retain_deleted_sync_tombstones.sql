-- Retains deletion markers so another device cannot reintroduce a deleted record by retrying its client key.
ALTER TABLE periods ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE moods ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE contacts ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE symptoms ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT FALSE;
