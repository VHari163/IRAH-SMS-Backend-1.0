package com.studentsmanagement.students_management.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
    @NotBlank(message = "User ID is required")
    @Size(max = 120, message = "User ID is too long")
    String userId,

    @NotBlank(message = "Password is required")
    @Size(max = 128, message = "Password is too long")
    String password
) {}
