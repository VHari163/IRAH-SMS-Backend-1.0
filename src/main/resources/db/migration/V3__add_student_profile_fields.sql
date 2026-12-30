ALTER TABLE students ADD COLUMN date_of_birth VARCHAR(32) NULL AFTER full_name;
ALTER TABLE students ADD COLUMN blood_group VARCHAR(12) NULL AFTER date_of_birth;
ALTER TABLE students ADD COLUMN father_name VARCHAR(120) NULL AFTER mobile;
ALTER TABLE students ADD COLUMN mother_name VARCHAR(120) NULL AFTER father_mobile;
