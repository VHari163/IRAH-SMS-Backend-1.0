package com.studentsmanagement.students_management.dto;

import jakarta.validation.constraints.*;

public record StudentRequest(
    @NotBlank(message = "Roll number is required")
    @Size(max = 32)
    @Pattern(regexp = "^[A-Za-z0-9\\-_]+$", message = "Roll number contains invalid characters")
    String rollNumber,

    @NotBlank(message = "Admission number is required")
    @Size(max = 32)
    @Pattern(regexp = "^[A-Za-z0-9\\-_]+$", message = "Admission number contains invalid characters")
    String admissionNumber,

    @NotBlank(message = "Student name is required")
    @Size(max = 120)
    String fullName,

    @NotBlank(message = "Academic year is required")
    @Pattern(regexp = "^(Second Year|Third Year|Final Year)$", message = "Invalid academic year")
    String academicYear,

    @NotNull(message = "Semester is required")
    @Min(value = 3, message = "Semester must be between 3 and 8")
    @Max(value = 8, message = "Semester must be between 3 and 8")
    Integer semester,

    @Size(max = 20)
    String academicSession,

    @Email(message = "Invalid email format")
    @Size(max = 120)
    String email,

    @Size(max = 20)
    @Pattern(regexp = "^$|^[0-9+\\-\\s]{7,20}$", message = "Invalid mobile number")
    String mobile,

    @Size(max = 20)
    @Pattern(regexp = "^$|^[0-9+\\-\\s]{7,20}$", message = "Invalid father mobile number")
    String fatherMobile,

    @Size(max = 20)
    @Pattern(regexp = "^$|^[0-9+\\-\\s]{7,20}$", message = "Invalid mother mobile number")
    String motherMobile,

    @Size(max = 32)
    String dateOfBirth,

    @Size(max = 12)
    String bloodGroup,

    @Size(max = 120)
    String fatherName,

    @Size(max = 120)
    String motherName,

    @Size(max = 32)
    @Pattern(regexp = "^$|^(Convener|Management)$", message = "Quota must be Convener or Management")
    String admissionCategory,

    @Size(max = 32)
    @Pattern(regexp = "^$|^(Hosteller|Day Scholar)$", message = "Residence must be Hosteller or Day Scholar")
    String residenceType
) {}
