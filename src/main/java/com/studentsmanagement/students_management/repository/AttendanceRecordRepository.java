package com.studentsmanagement.students_management.repository;

import com.studentsmanagement.students_management.entity.AttendanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, Long> {
    Optional<AttendanceRecord> findByStudentIdAndSemesterAndYearNumAndMonthNum(
            Long studentId, Integer semester, Integer yearNum, Integer monthNum);

    List<AttendanceRecord> findByStudentIdOrderByYearNumAscMonthNumAsc(Long studentId);

    List<AttendanceRecord> findByStudentIdAndSemesterOrderByYearNumAscMonthNumAsc(Long studentId, Integer semester);

    @Query("""
        SELECT DISTINCT ar FROM AttendanceRecord ar
        JOIN FETCH ar.student s
        LEFT JOIN FETCH ar.entries e
        WHERE ar.yearNum = :yearNum AND ar.monthNum = :monthNum
          AND (:academicYear IS NULL OR ar.academicYear = :academicYear)
          AND (:semester IS NULL OR ar.semester = :semester)
        ORDER BY s.rollNumber ASC
        """)
    List<AttendanceRecord> findMonthly(
            @Param("yearNum") Integer yearNum,
            @Param("monthNum") Integer monthNum,
            @Param("academicYear") String academicYear,
            @Param("semester") Integer semester);
}
