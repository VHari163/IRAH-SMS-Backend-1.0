package com.studentsmanagement.students_management.repository;

import com.studentsmanagement.students_management.entity.AcademicHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AcademicHistoryRepository extends JpaRepository<AcademicHistory, Long> {
    List<AcademicHistory> findByStudentIdOrderByPromotedAtDesc(Long studentId);
}
