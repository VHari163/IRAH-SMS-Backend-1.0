package com.studentsmanagement.students_management.controller;

import com.studentsmanagement.students_management.dto.ChangePasswordRequest;
import com.studentsmanagement.students_management.dto.LoginRequest;
import com.studentsmanagement.students_management.dto.LoginResponse;
import com.studentsmanagement.students_management.dto.UserProfileResponse;
import com.studentsmanagement.students_management.entity.UserAccount;
import com.studentsmanagement.students_management.exception.ApiException;
import com.studentsmanagement.students_management.repository.StudentRepository;
import com.studentsmanagement.students_management.repository.UserAccountRepository;
import com.studentsmanagement.students_management.service.AuditService;
import com.studentsmanagement.students_management.service.AuthService;
import com.studentsmanagement.students_management.service.PhotoStorageService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final UserAccountRepository userRepo;
    private final StudentRepository studentRepo;
    private final PhotoStorageService photoStorage;
    private final AuditService auditService;

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return ResponseEntity.ok(authService.login(request, clientIp(http)));
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> me(Authentication auth) {
        return ResponseEntity.ok(authService.getCurrentProfile(auth.getName()));
    }

    @PostMapping("/change-password")
    public ResponseEntity<Map<String, String>> changePassword(
            Authentication auth,
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest http) {
        authService.changeOwnPassword(auth.getName(), request, clientIp(http));
        return ResponseEntity.ok(Map.of("message", "Password updated successfully."));
    }

    /**
     * Allows ADMIN, FACULTY, or STUDENT to upload/update their own profile photo.
     */
    @PostMapping(value = "/me/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UserProfileResponse> uploadMyPhoto(
            Authentication auth,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest http) {
        UserAccount user = userRepo.findByUserIdIgnoreCase(auth.getName())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Account not found."));
        String stored = photoStorage.store(file, user.getPhotoPath());
        user.setPhotoPath(stored);
        userRepo.save(user);

        // Keep student profile photo in sync when a student updates their own photo
        studentRepo.findByRollNumberIgnoreCase(user.getUserId()).ifPresent(s -> {
            s.setPhotoPath(stored);
            studentRepo.save(s);
        });

        auditService.log(user.getUserId(), user.getRole().name(), "SELF_PHOTO_UPDATED",
                "USER", user.getUserId(), "Uploaded profile photo", clientIp(http));
        return ResponseEntity.ok(authService.toProfile(user));
    }

    private String clientIp(HttpServletRequest req) {
        return req.getRemoteAddr();
    }
}
