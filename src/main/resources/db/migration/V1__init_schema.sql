-- Students Management System - Initial Schema (MySQL 8+)
-- Institution: Mother Theresa Institute of Engineering & Technology (HR)
-- Department: CSE - Data Science

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    email VARCHAR(120) NULL,
    password_hash VARCHAR(120) NOT NULL,
    role VARCHAR(20) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    department VARCHAR(100) NOT NULL DEFAULT 'CSE - Data Science',
    photo_path VARCHAR(255) NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    must_change_password BOOLEAN NOT NULL DEFAULT FALSE,
    failed_attempts INT NOT NULL DEFAULT 0,
    locked_until TIMESTAMP NULL,
    last_login_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_user_id UNIQUE (user_id),
    CONSTRAINT uk_users_email UNIQUE (email),
    INDEX idx_users_role (role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS students (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_pk BIGINT NOT NULL,
    roll_number VARCHAR(32) NOT NULL,
    admission_number VARCHAR(32) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    academic_year VARCHAR(32) NOT NULL,
    semester INT NOT NULL,
    academic_session VARCHAR(20) NOT NULL DEFAULT '2024-25',
    department VARCHAR(100) NOT NULL DEFAULT 'CSE - Data Science',
    email VARCHAR(120) NULL,
    mobile VARCHAR(20) NULL,
    father_mobile VARCHAR(20) NULL,
    mother_mobile VARCHAR(20) NULL,
    photo_path VARCHAR(255) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_students_user_pk UNIQUE (user_pk),
    CONSTRAINT uk_students_roll UNIQUE (roll_number),
    CONSTRAINT uk_students_admission UNIQUE (admission_number),
    CONSTRAINT fk_students_user FOREIGN KEY (user_pk) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_students_year_sem (academic_year, semester)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS subjects (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    academic_year VARCHAR(32) NOT NULL,
    semester INT NOT NULL,
    subject_name VARCHAR(80) NOT NULL,
    display_order INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_subjects_year_sem_name UNIQUE (academic_year, semester, subject_name),
    INDEX idx_subjects_year_sem (academic_year, semester)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS attendance_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    academic_year VARCHAR(32) NOT NULL,
    semester INT NOT NULL,
    year_num INT NOT NULL,
    month_num INT NOT NULL,
    total_present INT NOT NULL DEFAULT 0,
    total_classes INT NOT NULL DEFAULT 0,
    percentage DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    updated_by VARCHAR(64) NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_att_student_period_sem UNIQUE (student_id, semester, year_num, month_num),
    CONSTRAINT fk_att_student FOREIGN KEY (student_id) REFERENCES students (id) ON DELETE CASCADE,
    INDEX idx_att_period (year_num, month_num, academic_year, semester)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS attendance_subject_entries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attendance_record_id BIGINT NOT NULL,
    subject_name VARCHAR(80) NOT NULL,
    present_classes INT NOT NULL DEFAULT 0,
    total_classes INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_att_entry_rec_subj UNIQUE (attendance_record_id, subject_name),
    CONSTRAINT fk_att_entry_record FOREIGN KEY (attendance_record_id) REFERENCES attendance_records (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS marks_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    academic_year VARCHAR(32) NOT NULL,
    semester INT NOT NULL,
    subject_name VARCHAR(80) NOT NULL,
    mid1_marks DECIMAL(5,2) NULL,
    mid2_marks DECIMAL(5,2) NULL,
    internal_marks DECIMAL(5,2) NULL,
    external_marks DECIMAL(5,2) NULL,
    total_marks DECIMAL(5,2) NULL,
    max_marks DECIMAL(5,2) NOT NULL DEFAULT 100.00,
    grade VARCHAR(8) NULL,
    updated_by VARCHAR(64) NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_marks_student_sem_subj UNIQUE (student_id, semester, subject_name),
    CONSTRAINT fk_marks_student FOREIGN KEY (student_id) REFERENCES students (id) ON DELETE CASCADE,
    INDEX idx_marks_year_sem (academic_year, semester)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS academic_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    from_year VARCHAR(32) NOT NULL,
    from_semester INT NOT NULL,
    to_year VARCHAR(32) NOT NULL,
    to_semester INT NOT NULL,
    attendance_percentage DECIMAL(5,2) NULL,
    promoted_by VARCHAR(64) NULL,
    promoted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_history_student FOREIGN KEY (student_id) REFERENCES students (id) ON DELETE CASCADE,
    INDEX idx_history_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_user_id VARCHAR(64) NULL,
    actor_role VARCHAR(20) NULL,
    action VARCHAR(64) NOT NULL,
    target_type VARCHAR(40) NULL,
    target_id VARCHAR(64) NULL,
    details VARCHAR(500) NULL,
    ip_address VARCHAR(64) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_audit_created (created_at),
    INDEX idx_audit_actor (actor_user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
