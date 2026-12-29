package com.studentsmanagement.students_management.controller;

import com.studentsmanagement.students_management.dto.StudentResponse;
import com.studentsmanagement.students_management.entity.Student;
import com.studentsmanagement.students_management.service.AttendanceService;
import com.studentsmanagement.students_management.service.MarksService;
import com.studentsmanagement.students_management.service.StudentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Self-service read-only portal for students.
 * Identity is strictly derived from the verified JWT subject — never from request params (prevents IDOR).
 */
@RestController
@RequestMapping("/api/student")
@RequiredArgsConstructor
public class StudentPortalController {

    private final StudentService studentService;
    private final AttendanceService attendanceService;
    private final MarksService marksService;

    @GetMapping("/profile")
    public ResponseEntity<StudentResponse> myProfile(Authentication auth) {
        return ResponseEntity.ok(studentService.getByRollNumber(auth.getName()));
    }

    @PutMapping("/profile")
    public ResponseEntity<StudentResponse> updateMyContact(
            Authentication auth,
            @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(studentService.updateContact(
                auth.getName(),
                body.get("email"),
                body.get("mobile")));
    }

    @GetMapping("/attendance")
    public ResponseEntity<List<Map<String, Object>>> myAttendance(Authentication auth) {
        Student student = studentService.findByRoll(auth.getName());
        return ResponseEntity.ok(attendanceService.getStudentAttendance(student.getId()));
    }

    @GetMapping("/marks")
    public ResponseEntity<List<Map<String, Object>>> myMarks(Authentication auth) {
        Student student = studentService.findByRoll(auth.getName());
        return ResponseEntity.ok(marksService.listForStudent(student.getId()));
    }

    @GetMapping("/marks/rank")
    public ResponseEntity<Map<String, Object>> myMarksRank(
            Authentication auth,
            @org.springframework.web.bind.annotation.RequestParam Integer semester,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "MID1") String examType) {
        Student student = studentService.findByRoll(auth.getName());
        return ResponseEntity.ok(marksService.computeStudentRank(student, semester, examType));
    }
}
