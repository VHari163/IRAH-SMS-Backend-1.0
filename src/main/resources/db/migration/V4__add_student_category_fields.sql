ALTER TABLE students ADD COLUMN admission_category VARCHAR(32) NULL AFTER department;
ALTER TABLE students ADD COLUMN residence_type VARCHAR(32) NULL AFTER admission_category;
