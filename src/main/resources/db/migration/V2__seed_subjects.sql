-- Default Subject Configurations (Regulation R23 - CSE Data Science)
-- II Year - I Semester (Semester 3)
INSERT INTO subjects (academic_year, semester, subject_name, display_order) VALUES
('Second Year', 3, 'DM&GT', 1),
('Second Year', 3, 'IDS', 2),
('Second Year', 3, 'ADS&A', 3),
('Second Year', 3, 'OOPJ', 4),
('Second Year', 3, 'UHV', 5),
('Second Year', 3, 'PP', 6),
('Second Year', 3, 'IDS LAB', 7),
('Second Year', 3, 'OOPJ LAB', 8),
('Second Year', 3, 'PP LAB', 9),
('Second Year', 3, 'ES', 10)
ON DUPLICATE KEY UPDATE display_order = VALUES(display_order);

-- II Year - II Semester (Semester 4)
INSERT INTO subjects (academic_year, semester, subject_name, display_order) VALUES
('Second Year', 4, 'P&S', 1),
('Second Year', 4, 'DBMS', 2),
('Second Year', 4, 'OS', 3),
('Second Year', 4, 'SE', 4),
('Second Year', 4, 'DMBI', 5),
('Second Year', 4, 'FSD', 6),
('Second Year', 4, 'DBMS LAB', 7),
('Second Year', 4, 'OS LAB', 8),
('Second Year', 4, 'FSD LAB', 9),
('Second Year', 4, 'DT&I', 10)
ON DUPLICATE KEY UPDATE display_order = VALUES(display_order);
