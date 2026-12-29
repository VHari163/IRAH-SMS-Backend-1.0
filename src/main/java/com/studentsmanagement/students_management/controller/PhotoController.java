package com.studentsmanagement.students_management.controller;

import com.studentsmanagement.students_management.entity.Student;
import com.studentsmanagement.students_management.entity.UserAccount;
import com.studentsmanagement.students_management.exception.ApiException;
import com.studentsmanagement.students_management.repository.StudentRepository;
import com.studentsmanagement.students_management.repository.UserAccountRepository;
import com.studentsmanagement.students_management.service.PhotoStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/photos")
@RequiredArgsConstructor
public class PhotoController {

    private final UserAccountRepository userRepo;
    private final StudentRepository studentRepo;
    private final PhotoStorageService photoStorage;

    @GetMapping("/users/{userId}")
    public ResponseEntity<Resource> getUserPhoto(@PathVariable String userId, Authentication auth) {
        boolean isStaff = hasRole(auth, "ROLE_ADMIN") || hasRole(auth, "ROLE_FACULTY");
        if (!isStaff && !auth.getName().equalsIgnoreCase(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Access denied.");
        }
        UserAccount user = userRepo.findByUserIdIgnoreCase(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Photo not found."));
        return servePhoto(user.getPhotoPath());
    }

    @GetMapping("/students/{rollNumber}")
    public ResponseEntity<Resource> getStudentPhoto(@PathVariable String rollNumber, Authentication auth) {
        boolean isStaff = hasRole(auth, "ROLE_ADMIN") || hasRole(auth, "ROLE_FACULTY");
        if (!isStaff && !auth.getName().equalsIgnoreCase(rollNumber)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Access denied.");
        }
        Student student = studentRepo.findByRollNumberIgnoreCase(rollNumber)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Photo not found."));
        return servePhoto(student.getPhotoPath());
    }

    private ResponseEntity<Resource> servePhoto(String filename) {
        Resource resource = photoStorage.loadAsResource(filename);
        String contentType = photoStorage.contentTypeFor(filename);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=3600")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(contentType))
                .body(resource);
    }

    private boolean hasRole(Authentication auth, String role) {
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role::equals);
    }
}
