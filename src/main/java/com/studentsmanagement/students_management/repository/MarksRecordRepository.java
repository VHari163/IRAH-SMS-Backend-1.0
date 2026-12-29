package com.studentsmanagement.students_management.repository;

import com.studentsmanagement.students_management.entity.MarksRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MarksRecordRepository extends JpaRepository<MarksRecord, Long> {
    List<MarksRecord> findByStudentIdOrderBySemesterAscSubjectNameAsc(Long studentId);
    List<MarksRecord> findByStudentIdAndSemesterOrderBySubjectNameAsc(Long studentId, Integer semester);
    List<MarksRecord> findByAcademicYearAndSemesterOrderByStudentRollNumberAscSubjectNameAsc(String academicYear, Integer semester);
    Optional<MarksRecord> findByStudentIdAndSemesterAndSubjectNameIgnoreCase(Long studentId, Integer semester, String subjectName);
}
