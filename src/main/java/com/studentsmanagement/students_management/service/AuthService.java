package com.studentsmanagement.students_management.service;

import com.studentsmanagement.students_management.dto.ChangePasswordRequest;
import com.studentsmanagement.students_management.dto.LoginRequest;
import com.studentsmanagement.students_management.dto.LoginResponse;
import com.studentsmanagement.students_management.dto.UserProfileResponse;
import com.studentsmanagement.students_management.entity.UserAccount;
import com.studentsmanagement.students_management.exception.ApiException;
import com.studentsmanagement.students_management.repository.UserAccountRepository;
import com.studentsmanagement.students_management.security.JwtService;
import com.studentsmanagement.students_management.security.LoginRateLimiter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserAccountRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginRateLimiter rateLimiter;
    private final AuditService auditService;

    @Value("${app.security.max-login-attempts:5}")
    private int maxLoginAttempts;

    @Value("${app.security.lockout-minutes:15}")
    private int lockoutMinutes;

    @Transactional
    public LoginResponse login(LoginRequest request, String ipAddress) {
        String identifier = request.userId().trim();
        if (!rateLimiter.allow(ipAddress + ":" + identifier.toLowerCase()) || !rateLimiter.allow(ipAddress)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many login attempts. Please wait a minute and try again.");
        }

        UserAccount user = userRepo.findByUserIdIgnoreCaseOrEmailIgnoreCase(identifier, identifier)
                .orElse(null);

        // Always return generic error message to prevent username enumeration
        if (user == null || !user.isActive()) {
            auditService.log(identifier, null, "LOGIN_FAILED", "USER", identifier, "Invalid credentials or inactive", ipAddress);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid user ID or password.");
        }

        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(Instant.now())) {
            auditService.log(user.getUserId(), user.getRole().name(), "LOGIN_LOCKED", "USER", user.getUserId(), "Account temporarily locked", ipAddress);
            throw new ApiException(HttpStatus.LOCKED, "Account temporarily locked due to multiple failed attempts. Try again later.");
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            int attempts = user.getFailedAttempts() + 1;
            user.setFailedAttempts(attempts);
            if (attempts >= maxLoginAttempts) {
                user.setLockedUntil(Instant.now().plus(Duration.ofMinutes(lockoutMinutes)));
                user.setFailedAttempts(0);
            }
            userRepo.save(user);
            auditService.log(user.getUserId(), user.getRole().name(), "LOGIN_FAILED", "USER", user.getUserId(), "Bad password", ipAddress);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid user ID or password.");
        }

        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(Instant.now());
        userRepo.save(user);

        String token = jwtService.generateToken(user.getUserId(), user.getRole(), user.getFullName());
        auditService.log(user.getUserId(), user.getRole().name(), "LOGIN_SUCCESS", "USER", user.getUserId(), "Signed in", ipAddress);

        return new LoginResponse(token, "Bearer", jwtService.getExpirationSeconds(), toProfile(user));
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentProfile(String userId) {
        UserAccount user = userRepo.findByUserIdIgnoreCase(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Account not found."));
        return toProfile(user);
    }

    @Transactional
    public void changeOwnPassword(String userId, ChangePasswordRequest req, String ipAddress) {
        if (!req.newPassword().equals(req.confirmPassword())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New password and confirmation do not match.");
        }

        UserAccount user = userRepo.findByUserIdIgnoreCase(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Account not found."));

        if (req.currentPassword() == null || req.currentPassword().isBlank()
                || !passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }

        if (passwordEncoder.matches(req.newPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New password must be different from the current password.");
        }

        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        user.setMustChangePassword(false);
        userRepo.save(user);
        auditService.log(user.getUserId(), user.getRole().name(), "PASSWORD_CHANGED", "USER", user.getUserId(), "Self-service password update", ipAddress);
    }

    public UserProfileResponse toProfile(UserAccount user) {
        boolean hasPhoto = user.getPhotoPath() != null && !user.getPhotoPath().isBlank();
        String photoUrl = hasPhoto ? "/api/photos/users/" + user.getUserId() : null;
        return new UserProfileResponse(
                user.getUserId(),
                user.getEmail(),
                user.getRole(),
                user.getFullName(),
                user.getDepartment(),
                user.isMustChangePassword(),
                hasPhoto,
                photoUrl
        );
    }
}
