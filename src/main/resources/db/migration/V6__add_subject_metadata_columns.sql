ALTER TABLE subjects
    ADD COLUMN subject_code VARCHAR(40) NULL AFTER semester,
    ADD COLUMN subject_short_form VARCHAR(40) NULL AFTER subject_code,
    ADD COLUMN faculty_id VARCHAR(60) NULL AFTER faculty_name;
