package com.studentsmanagement.students_management.dto;

import com.studentsmanagement.students_management.entity.Role;

public record UserProfileResponse(
    String userId,
    String email,
    Role role,
    String fullName,
    String department,
    boolean mustChangePassword,
    boolean hasPhoto,
    String photoUrl
) {}
