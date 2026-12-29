package com.studentsmanagement.students_management.controller;

import com.studentsmanagement.students_management.dto.CreateFacultyRequest;
import com.studentsmanagement.students_management.dto.UserProfileResponse;
import com.studentsmanagement.students_management.entity.AuditLog;
import com.studentsmanagement.students_management.entity.Role;
import com.studentsmanagement.students_management.entity.UserAccount;
import com.studentsmanagement.students_management.exception.ApiException;
import com.studentsmanagement.students_management.repository.AuditLogRepository;
import com.studentsmanagement.students_management.repository.UserAccountRepository;
import com.studentsmanagement.students_management.service.AuditService;
import com.studentsmanagement.students_management.service.AuthService;
import com.studentsmanagement.students_management.service.PhotoStorageService;
import com.studentsmanagement.students_management.service.StudentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserAccountRepository userRepo;
    private final AuditLogRepository auditRepo;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final StudentService studentService;
    private final PhotoStorageService photoStorage;
    private final AuditService auditService;

    @GetMapping("/faculty")
    public ResponseEntity<List<UserProfileResponse>> listFaculty() {
        return ResponseEntity.ok(userRepo.findByRoleOrderByFullNameAsc(Role.FACULTY)
                .stream().map(authService::toProfile).toList());
    }

    @PostMapping("/faculty")
    public ResponseEntity<UserProfileResponse> createFaculty(
            @Valid @RequestBody CreateFacultyRequest req,
            Authentication auth,
            HttpServletRequest http) {
        if (userRepo.existsByUserIdIgnoreCase(req.userId().trim()) || userRepo.existsByEmailIgnoreCase(req.email().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "User ID or email already exists.");
        }
        UserAccount faculty = userRepo.save(UserAccount.builder()
                .userId(req.userId().trim())
                .email(req.email().trim().toLowerCase())
                .fullName(req.fullName().trim())
                .passwordHash(passwordEncoder.encode(req.password()))
                .role(Role.FACULTY)
                .department("CSE - Data Science")
                .mustChangePassword(true)
                .active(true)
                .build());
        auditService.log(auth.getName(), "ADMIN", "FACULTY_CREATED", "USER", faculty.getUserId(), faculty.getEmail(), http.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.toProfile(faculty));
    }

    @PostMapping(value = "/users/{userId}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UserProfileResponse> uploadUserPhoto(
            @PathVariable String userId,
            @RequestParam("file") MultipartFile file,
            Authentication auth,
            HttpServletRequest http) {
        UserAccount user = userRepo.findByUserIdIgnoreCase(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
        String stored = photoStorage.store(file, user.getPhotoPath());
        user.setPhotoPath(stored);
        userRepo.save(user);
        auditService.log(auth.getName(), "ADMIN", "USER_PHOTO_UPDATED", "USER", user.getUserId(), "Updated by admin", http.getRemoteAddr());
        return ResponseEntity.ok(authService.toProfile(user));
    }

    @DeleteMapping("/students/final-year")
    public ResponseEntity<Map<String, Object>> deleteFinalYear(Authentication auth, HttpServletRequest http) {
        return ResponseEntity.ok(studentService.deleteByAcademicYear("Final Year", auth.getName(), "ADMIN", http.getRemoteAddr()));
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<List<AuditLog>> auditLogs() {
        return ResponseEntity.ok(auditRepo.findTop100ByOrderByCreatedAtDesc());
    }
}
