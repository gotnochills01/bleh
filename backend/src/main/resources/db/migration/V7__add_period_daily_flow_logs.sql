-- Stores one upsertable daily flow value per authenticated user and date.
-- Existing period episode rows and history are untouched.
CREATE TABLE IF NOT EXISTS period_flow_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    log_date DATE NOT NULL,
    flow_level VARCHAR(20) NOT NULL,
    client_record_id VARCHAR(36) NOT NULL,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_period_flow_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_period_flow_user_date (user_id, log_date),
    UNIQUE KEY uq_period_flow_user_client_record (user_id, client_record_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
