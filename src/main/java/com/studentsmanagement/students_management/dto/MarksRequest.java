package com.studentsmanagement.students_management.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record MarksRequest(
    @NotBlank String rollNumber,
    @NotBlank @Pattern(regexp = "^(Second Year|Third Year|Final Year)$") String academicYear,
    @NotNull @Min(3) @Max(8) Integer semester,
    @NotBlank @Size(max = 80) String subjectName,
    @DecimalMin("0") @DecimalMax("100") BigDecimal mid1Marks,
    @DecimalMin("0") @DecimalMax("100") BigDecimal mid2Marks,
    @DecimalMin("0") @DecimalMax("100") BigDecimal internalMarks,
    @DecimalMin("0") @DecimalMax("100") BigDecimal externalMarks,
    @DecimalMin("1") @DecimalMax("200") BigDecimal maxMarks
) {}
