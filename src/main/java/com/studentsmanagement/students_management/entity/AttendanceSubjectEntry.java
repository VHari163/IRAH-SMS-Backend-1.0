package com.studentsmanagement.students_management.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "attendance_subject_entries", uniqueConstraints = {
    @UniqueConstraint(name = "uk_att_entry_rec_subj", columnNames = {"attendance_record_id", "subject_name"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AttendanceSubjectEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attendance_record_id", nullable = false)
    private AttendanceRecord attendanceRecord;

    @Column(name = "subject_name", nullable = false, length = 80)
    private String subjectName;

    @Column(name = "present_classes", nullable = false)
    @Builder.Default
    private Integer presentClasses = 0;

    @Column(name = "total_classes", nullable = false)
    @Builder.Default
    private Integer totalClasses = 0;
}
