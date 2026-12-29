package com.studentsmanagement.students_management.dto;

public record LoginResponse(
    String token,
    String tokenType,
    long expiresIn,
    UserProfileResponse user
) {}
