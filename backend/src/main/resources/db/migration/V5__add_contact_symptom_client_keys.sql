-- Adds nullable retry keys. Existing records are preserved and remain readable.
ALTER TABLE contacts ADD COLUMN client_record_id VARCHAR(36) NULL;
ALTER TABLE symptoms ADD COLUMN client_record_id VARCHAR(36) NULL;
CREATE UNIQUE INDEX uq_contact_user_client_record ON contacts(user_id, client_record_id);
CREATE UNIQUE INDEX uq_symptom_user_client_record ON symptoms(user_id, client_record_id);
