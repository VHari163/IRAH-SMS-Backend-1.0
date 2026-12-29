package com.studentsmanagement.students_management.dto;

import jakarta.validation.constraints.*;
import java.util.List;

public record SubjectConfigRequest(
    @NotBlank @Pattern(regexp = "^(Second Year|Third Year|Final Year)$")
    String academicYear,

    @NotNull @Min(3) @Max(8)
    Integer semester,

    @NotEmpty(message = "At least one subject is required")
    List<@NotBlank @Size(max = 80) String> subjects
) {}
