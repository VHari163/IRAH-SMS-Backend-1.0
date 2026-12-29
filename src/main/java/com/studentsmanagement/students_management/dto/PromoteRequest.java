package com.studentsmanagement.students_management.dto;

import jakarta.validation.constraints.*;
import java.util.List;

public record PromoteRequest(
    @NotEmpty(message = "Select at least one student")
    List<@NotBlank String> rollNumbers,

    @NotBlank @Pattern(regexp = "^(Second Year|Third Year|Final Year)$")
    String targetYear,

    @NotNull @Min(3) @Max(8)
    Integer targetSemester
) {}
