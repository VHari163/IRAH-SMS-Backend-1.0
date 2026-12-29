package com.studentsmanagement.students_management.repository;

import com.studentsmanagement.students_management.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    Optional<Student> findByRollNumberIgnoreCase(String rollNumber);
    Optional<Student> findByAdmissionNumberIgnoreCase(String admissionNumber);
    Optional<Student> findByRollNumberIgnoreCaseOrAdmissionNumberIgnoreCase(String roll, String admission);
    List<Student> findByAcademicYearOrderByRollNumberAsc(String academicYear);
    List<Student> findByAcademicYearAndSemesterOrderByRollNumberAsc(String academicYear, Integer semester);
    List<Student> findAllByOrderByRollNumberAsc();
    long countByAcademicYear(String academicYear);
    void deleteByAcademicYear(String academicYear);

    @Query("""
        SELECT s FROM Student s
        WHERE (:year IS NULL OR s.academicYear = :year)
          AND (:admissionCategory IS NULL OR LOWER(s.admissionCategory) = LOWER(:admissionCategory))
          AND (:residenceType IS NULL OR LOWER(s.residenceType) = LOWER(:residenceType))
          AND (:q IS NULL OR LOWER(s.fullName) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(s.rollNumber) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(s.admissionNumber) LIKE LOWER(CONCAT('%', :q, '%')))
        ORDER BY s.rollNumber ASC
        """)
    List<Student> search(@Param("year") String year,
                         @Param("admissionCategory") String admissionCategory,
                         @Param("residenceType") String residenceType,
                         @Param("q") String query);
}
