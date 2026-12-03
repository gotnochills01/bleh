-- Review-only additive migration for profile, symptom notes, quiz answers, and checklist.
-- This file has NOT been run. Back up mahila_db and inspect its real schema before applying.
-- No existing rows are deleted, reset, truncated, or overwritten.
USE mahila_db;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='users' AND COLUMN_NAME='phone_number')=0,
  'ALTER TABLE users ADD COLUMN phone_number VARCHAR(30) NULL', 'SELECT 1'); PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='users' AND COLUMN_NAME='profile_photo')=0,
  'ALTER TABLE users ADD COLUMN profile_photo MEDIUMBLOB NULL', 'SELECT 1'); PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='symptoms' AND COLUMN_NAME='notes')=0,
  'ALTER TABLE symptoms ADD COLUMN notes TEXT NULL', 'SELECT 1'); PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='notifications' AND COLUMN_NAME='client_event_id')=0,
  'ALTER TABLE notifications ADD COLUMN client_event_id VARCHAR(36) NULL', 'SELECT 1'); PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='notifications' AND INDEX_NAME='uq_notifications_user_event')=0,
  'ALTER TABLE notifications ADD UNIQUE INDEX uq_notifications_user_event (user_id, client_event_id)', 'SELECT 1'); PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

CREATE TABLE IF NOT EXISTS user_quiz_answers (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  progress_id BIGINT NOT NULL,
  question_id BIGINT NOT NULL,
  selected_option_index INT NOT NULL,
  is_correct BOOLEAN NOT NULL,
  answered_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_quiz_answer_attempt_question UNIQUE (progress_id, question_id),
  INDEX idx_quiz_answers_user_time (user_id, answered_at),
  CONSTRAINT fk_quiz_answers_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_quiz_answers_progress FOREIGN KEY (progress_id) REFERENCES user_quiz_progress(id) ON DELETE CASCADE,
  CONSTRAINT fk_quiz_answers_question FOREIGN KEY (question_id) REFERENCES awareness_quiz_questions(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS health_checklist_items (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  checklist_date DATE NOT NULL,
  item_key VARCHAR(40) NOT NULL,
  is_completed BOOLEAN NOT NULL DEFAULT FALSE,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT uk_checklist_user_date_item UNIQUE (user_id, checklist_date, item_key),
  INDEX idx_checklist_user_date (user_id, checklist_date),
  CONSTRAINT fk_checklist_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
