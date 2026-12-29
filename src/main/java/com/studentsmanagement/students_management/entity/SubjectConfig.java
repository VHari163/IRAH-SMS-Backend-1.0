package com.studentsmanagement.students_management.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "subjects", uniqueConstraints = {
    @UniqueConstraint(name = "uk_subjects_year_sem_name", columnNames = {"academic_year", "semester", "subject_name"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubjectConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "academic_year", nullable = false, length = 32)
    private String academicYear;

    @Column(name = "semester", nullable = false)
    private Integer semester;

    @Column(name = "subject_code", length = 40)
    private String subjectCode;

    @Column(name = "subject_short_form", length = 40)
    private String subjectShortForm;

    @Column(name = "subject_name", nullable = false, length = 80)
    private String subjectName;

    @Column(name = "faculty_name", length = 120)
    private String facultyName;

    @Column(name = "faculty_id", length = 60)
    private String facultyId;

    @Column(name = "display_order", nullable = false)
    @Builder.Default
    private Integer displayOrder = 0;
}
