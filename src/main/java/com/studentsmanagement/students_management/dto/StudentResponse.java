package com.studentsmanagement.students_management.dto;

import java.math.BigDecimal;

public record StudentResponse(
    Long id,
    String rollNumber,
    String admissionNumber,
    String fullName,
    String dateOfBirth,
    String bloodGroup,
    String academicYear,
    Integer semester,
    String academicSession,
    String department,
    String admissionCategory,
    String residenceType,
    String email,
    String mobile,
    String fatherName,
    String fatherMobile,
    String motherName,
    String motherMobile,
    boolean hasPhoto,
    String photoUrl,
    BigDecimal overallAttendancePercentage,
    boolean passwordSet
) {}
