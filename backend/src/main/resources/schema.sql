CREATE DATABASE IF NOT EXISTS mahila_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE mahila_db;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    phone_number VARCHAR(30),
    profile_photo MEDIUMBLOB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_user_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS health_profile (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    age INT NOT NULL,
    date_of_birth DATE,
    weight_kg DECIMAL(5,2),
    height_cm DECIMAL(5,2),
    blood_group VARCHAR(5),
    city VARCHAR(100),
    emergency_medical_notes TEXT,
    diagnosed_conditions TEXT,
    average_cycle_length INT DEFAULT 28,
    average_period_length INT DEFAULT 5,
    preferred_language VARCHAR(10) DEFAULT 'en',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS periods (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    client_record_id VARCHAR(36),
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    start_date DATE NOT NULL,
    end_date DATE,
    flow_level VARCHAR(20) DEFAULT 'MEDIUM',
    pain_scale INT CHECK (pain_scale BETWEEN 0 AND 10),
    notes TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_periods_user_date (user_id, start_date),
    UNIQUE KEY uq_period_user_client_record (user_id, client_record_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS symptoms (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    client_record_id VARCHAR(36),
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    symptom_name VARCHAR(100) NOT NULL,
    severity VARCHAR(20) DEFAULT 'MODERATE',
    logged_date DATE NOT NULL,
    notes TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_symptoms_user_date (user_id, logged_date),
    UNIQUE KEY uq_symptom_user_client_record (user_id, client_record_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS moods (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    client_record_id VARCHAR(36),
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    mood_type VARCHAR(20) NOT NULL,
    intensity INT DEFAULT 3 CHECK (intensity BETWEEN 1 AND 5),
    logged_date DATE NOT NULL,
    notes VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_moods_user_date (user_id, logged_date),
    UNIQUE KEY uq_mood_user_client_record (user_id, client_record_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS contacts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    client_record_id VARCHAR(36),
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    contact_name VARCHAR(100) NOT NULL,
    phone_number VARCHAR(20) NOT NULL,
    category VARCHAR(30) NOT NULL DEFAULT 'OTHER',
    is_favorite BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_contacts_user (user_id),
    UNIQUE KEY uq_contact_user_client_record (user_id, client_record_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS appointments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    doctor_name VARCHAR(100) NOT NULL,
    specialization VARCHAR(100),
    clinic_or_hospital VARCHAR(150),
    appointment_date_time DATETIME NOT NULL,
    is_completed BOOLEAN DEFAULT FALSE,
    notes TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_appointments_user (user_id, appointment_date_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS reminders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    reminder_type VARCHAR(30) NOT NULL,
    title VARCHAR(150) NOT NULL,
    reminder_time TIME NOT NULL,
    repeat_days VARCHAR(50),
    is_enabled BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_reminders_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS medications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    medication_name VARCHAR(100) NOT NULL,
    dosage VARCHAR(50),
    frequency VARCHAR(50),
    start_date DATE,
    end_date DATE,
    notes VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_medications_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    message TEXT NOT NULL,
    notification_type VARCHAR(50),
    client_event_id VARCHAR(36),
    is_read BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    UNIQUE KEY uq_notifications_user_event (user_id, client_event_id),
    INDEX idx_notifications_user (user_id, is_read)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS user_quiz_progress (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    difficulty VARCHAR(20) NOT NULL,
    score INT NOT NULL,
    total_questions INT NOT NULL,
    completed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Quiz bank tables are additive; they do not replace existing quiz progress.
CREATE TABLE IF NOT EXISTS awareness_quiz_questions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    question_key VARCHAR(100) NOT NULL UNIQUE,
    category VARCHAR(60) NOT NULL,
    difficulty VARCHAR(20) NOT NULL,
    question_text VARCHAR(500) NOT NULL,
    option_a VARCHAR(250) NOT NULL,
    option_b VARCHAR(250) NOT NULL,
    option_c VARCHAR(250) NOT NULL,
    option_d VARCHAR(250) NOT NULL,
    correct_option_index INT NOT NULL,
    explanation VARCHAR(1000) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    INDEX idx_awareness_quiz_category_active (category, is_active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS user_quiz_question_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    last_answered_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_quiz_history_user_question UNIQUE (user_id, question_id),
    INDEX idx_quiz_history_user_answered (user_id, last_answered_at),
    CONSTRAINT fk_quiz_history_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_quiz_history_question FOREIGN KEY (question_id) REFERENCES awareness_quiz_questions(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (progress_id) REFERENCES user_quiz_progress(id) ON DELETE CASCADE,
    FOREIGN KEY (question_id) REFERENCES awareness_quiz_questions(id) ON DELETE CASCADE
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
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS nutrition_recommendations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    cycle_phase VARCHAR(50) NOT NULL,
    meal_category VARCHAR(50) NOT NULL,
    food_item_name VARCHAR(150) NOT NULL,
    key_nutrients VARCHAR(255) NOT NULL,
    health_benefits TEXT,
    dietary_type VARCHAR(30) NOT NULL,
    budget_level VARCHAR(30) NOT NULL,
    evidence_level VARCHAR(50) NOT NULL,
    safety_warnings TEXT,
    evidence_url VARCHAR(255),
    created_at DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_nutrition_phase_diet (cycle_phase, dietary_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Nutrition seed data is maintained in db/migration/manual_nutrition_recommendations.sql.
-- Apply that reviewed script separately; keeping data out of schema initialization avoids duplicate seed rows.
