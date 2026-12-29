package com.studentsmanagement.students_management.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "academic_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AcademicHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(name = "from_year", nullable = false, length = 32)
    private String fromYear;

    @Column(name = "from_semester", nullable = false)
    private Integer fromSemester;

    @Column(name = "to_year", nullable = false, length = 32)
    private String toYear;

    @Column(name = "to_semester", nullable = false)
    private Integer toSemester;

    @Column(name = "attendance_percentage", precision = 5, scale = 2)
    private BigDecimal attendancePercentage;

    @Column(name = "promoted_by", length = 64)
    private String promotedBy;

    @Column(name = "promoted_at", nullable = false, updatable = false)
    private Instant promotedAt;

    @PrePersist
    void onCreate() {
        if (this.promotedAt == null) {
            this.promotedAt = Instant.now();
        }
    }
}
