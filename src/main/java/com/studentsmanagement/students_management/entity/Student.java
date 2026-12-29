package com.studentsmanagement.students_management.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "students")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_pk", nullable = false, unique = true)
    private UserAccount userAccount;

    @Column(name = "roll_number", nullable = false, unique = true, length = 32)
    private String rollNumber;

    @Column(name = "admission_number", nullable = false, unique = true, length = 32)
    private String admissionNumber;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(name = "date_of_birth", length = 32)
    private String dateOfBirth;

    @Column(name = "blood_group", length = 12)
    private String bloodGroup;

    @Column(name = "academic_year", nullable = false, length = 32)
    private String academicYear;

    @Column(name = "semester", nullable = false)
    private Integer semester;

    @Column(name = "academic_session", nullable = false, length = 20)
    @Builder.Default
    private String academicSession = "2024-25";

    @Column(name = "department", nullable = false, length = 100)
    @Builder.Default
    private String department = "CSE - Data Science";

    @Column(name = "admission_category", length = 32)
    private String admissionCategory;

    @Column(name = "residence_type", length = 32)
    private String residenceType;

    @Column(name = "email", length = 120)
    private String email;

    @Column(name = "mobile", length = 20)
    private String mobile;

    @Column(name = "father_name", length = 120)
    private String fatherName;

    @Column(name = "father_mobile", length = 20)
    private String fatherMobile;

    @Column(name = "mother_name", length = 120)
    private String motherName;

    @Column(name = "mother_mobile", length = 20)
    private String motherMobile;

    @Column(name = "photo_path", length = 255)
    private String photoPath;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
