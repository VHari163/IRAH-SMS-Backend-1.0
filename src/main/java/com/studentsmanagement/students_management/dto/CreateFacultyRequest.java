package com.studentsmanagement.students_management.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateFacultyRequest(
    @NotBlank @Size(max = 64) String userId,
    @NotBlank @Email @Size(max = 120) String email,
    @NotBlank @Size(max = 120) String fullName,
    @NotBlank @Size(min = 8, max = 128) String password
) {}
