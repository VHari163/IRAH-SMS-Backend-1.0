package com.studentsmanagement.students_management.repository;

import com.studentsmanagement.students_management.entity.SubjectConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SubjectConfigRepository extends JpaRepository<SubjectConfig, Long> {
    List<SubjectConfig> findByAcademicYearAndSemesterOrderByDisplayOrderAsc(String academicYear, Integer semester);
    List<SubjectConfig> findAllByOrderByAcademicYearAscSemesterAscDisplayOrderAsc();
    void deleteByAcademicYearAndSemester(String academicYear, Integer semester);
}
