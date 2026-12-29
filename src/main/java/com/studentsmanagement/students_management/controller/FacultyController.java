package com.studentsmanagement.students_management.controller;

import com.studentsmanagement.students_management.dto.*;
import com.studentsmanagement.students_management.entity.SubjectConfig;
import com.studentsmanagement.students_management.repository.SubjectConfigRepository;
import com.studentsmanagement.students_management.service.AttendanceService;
import com.studentsmanagement.students_management.service.MarksService;
import com.studentsmanagement.students_management.service.StudentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

@RestController
@RequestMapping("/api/faculty")
@RequiredArgsConstructor
public class FacultyController {

    private final StudentService studentService;
    private final AttendanceService attendanceService;
    private final MarksService marksService;
    private final SubjectConfigRepository subjectRepo;

    @GetMapping("/dashboard")
    public ResponseEntity<Map<String, Object>> dashboard() {
        return ResponseEntity.ok(studentService.dashboardStats());
    }

    @GetMapping("/students")
    public ResponseEntity<List<StudentResponse>> listStudents(
            @RequestParam(required = false) String year,
            @RequestParam(required = false) String admissionCategory,
            @RequestParam(required = false) String residenceType,
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(studentService.list(year, admissionCategory, residenceType, q));
    }

    @GetMapping("/students/{rollNumber}")
    public ResponseEntity<StudentResponse> getStudent(@PathVariable String rollNumber) {
        return ResponseEntity.ok(studentService.getByRollNumber(rollNumber));
    }

    @PostMapping("/students")
    public ResponseEntity<StudentResponse> saveStudent(
            @Valid @RequestBody StudentRequest request,
            Authentication auth,
            HttpServletRequest http) {
        return ResponseEntity.ok(studentService.upsert(request, auth.getName(), roleOf(auth), clientIp(http)));
    }

    @PostMapping(value = "/students/{rollNumber}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<StudentResponse> uploadStudentPhoto(
            @PathVariable String rollNumber,
            @RequestParam("file") MultipartFile file,
            Authentication auth,
            HttpServletRequest http) {
        return ResponseEntity.ok(studentService.updatePhoto(rollNumber, file, auth.getName(), roleOf(auth), clientIp(http)));
    }

    @PostMapping("/students/{rollNumber}/reset-password")
    public ResponseEntity<Map<String, String>> resetStudentPassword(
            @PathVariable String rollNumber,
            @Valid @RequestBody ChangePasswordRequest request,
            Authentication auth,
            HttpServletRequest http) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Passwords do not match."));
        }
        studentService.resetStudentPassword(rollNumber, request.newPassword(), auth.getName(), roleOf(auth), clientIp(http));
        return ResponseEntity.ok(Map.of("message", "Student password reset successfully."));
    }

    @PostMapping(value = "/students/bulk-import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> bulkImportStudents(
            @RequestParam("file") MultipartFile file,
            @RequestParam("academicYear") String academicYear,
            @RequestParam("semester") Integer semester,
            Authentication auth,
            HttpServletRequest http) {
        return ResponseEntity.ok(studentService.importStudentsFromExcel(
                file, academicYear, semester, auth.getName(), roleOf(auth), clientIp(http)));
    }

    @GetMapping("/subjects")
    public ResponseEntity<Map<String, List<String>>> getAllSubjects() {
        Map<String, List<String>> grouped = new LinkedHashMap<>();
        for (SubjectConfig sc : subjectRepo.findAllByOrderByAcademicYearAscSemesterAscDisplayOrderAsc()) {
            String key = sc.getAcademicYear() + "|" + sc.getSemester();
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(sc.getSubjectName());
        }
        return ResponseEntity.ok(grouped);
    }

    @GetMapping("/subjects/details")
    public ResponseEntity<Map<String, List<Map<String, String>>>> getAllSubjectDetails() {
        Map<String, List<Map<String, String>>> grouped = new LinkedHashMap<>();
        for (SubjectConfig sc : subjectRepo.findAllByOrderByAcademicYearAscSemesterAscDisplayOrderAsc()) {
            String key = sc.getAcademicYear() + "|" + sc.getSemester();
            Map<String, String> item = new LinkedHashMap<>();
            item.put("subjectCode", sc.getSubjectCode() == null ? "" : sc.getSubjectCode());
            item.put("subjectShortForm", sc.getSubjectShortForm() == null ? "" : sc.getSubjectShortForm());
            item.put("subjectName", sc.getSubjectName());
            item.put("facultyName", sc.getFacultyName() == null ? "" : sc.getFacultyName());
            item.put("facultyId", sc.getFacultyId() == null ? "" : sc.getFacultyId());
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(item);
        }
        return ResponseEntity.ok(grouped);
    }

    @PostMapping("/subjects/item")
    public ResponseEntity<Map<String, Object>> saveSubjectItem(@RequestBody Map<String, Object> body) {
        String academicYear = String.valueOf(body.getOrDefault("academicYear", "")).trim();
        int semester = body.get("semester") == null ? 0 : Integer.parseInt(String.valueOf(body.get("semester")));
        String subjectCode = body.get("subjectCode") == null ? "" : String.valueOf(body.get("subjectCode"));
        String subjectShortForm = body.get("subjectShortForm") == null ? "" : String.valueOf(body.get("subjectShortForm"));
        String subjectName = String.valueOf(body.getOrDefault("subjectName", "")).trim();
        String facultyName = body.get("facultyName") == null ? "" : String.valueOf(body.get("facultyName"));
        String facultyId = body.get("facultyId") == null ? "" : String.valueOf(body.get("facultyId"));
        if (academicYear.isEmpty() || semester <= 0 || subjectName.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "academicYear, semester, and subjectName are required."));
        }
        return ResponseEntity.ok(attendanceService.upsertSubjectItem(
                academicYear, semester, subjectCode, subjectShortForm, subjectName, facultyName, facultyId));
    }

    @PutMapping("/subjects/item")
    public ResponseEntity<Map<String, Object>> updateSubjectItem(@RequestBody Map<String, Object> body) {
        String academicYear = String.valueOf(body.getOrDefault("academicYear", "")).trim();
        int semester = body.get("semester") == null ? 0 : Integer.parseInt(String.valueOf(body.get("semester")));
        String originalSubjectName = body.get("originalSubjectName") == null ? "" : String.valueOf(body.get("originalSubjectName")).trim();
        String subjectCode = body.get("subjectCode") == null ? null : String.valueOf(body.get("subjectCode"));
        String subjectShortForm = body.get("subjectShortForm") == null ? null : String.valueOf(body.get("subjectShortForm"));
        String subjectName = String.valueOf(body.getOrDefault("subjectName", "")).trim();
        String facultyName = body.get("facultyName") == null ? null : String.valueOf(body.get("facultyName"));
        String facultyId = body.get("facultyId") == null ? null : String.valueOf(body.get("facultyId"));
        if (academicYear.isEmpty() || semester <= 0 || subjectName.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "academicYear, semester, and subjectName are required."));
        }
        return ResponseEntity.ok(attendanceService.updateSubjectItem(
                academicYear, semester, originalSubjectName, subjectCode, subjectShortForm, subjectName, facultyName, facultyId));
    }

    @DeleteMapping("/subjects/item")
    public ResponseEntity<Map<String, String>> deleteSubjectItem(
            @RequestParam String academicYear,
            @RequestParam int semester,
            @RequestParam String subjectName) {
        attendanceService.deleteSubjectItem(academicYear, semester, subjectName);
        return ResponseEntity.ok(Map.of("message", "Subject deleted.", "subjectName", subjectName));
    }

    @PostMapping(value = "/subjects/bulk-import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> bulkImportSubjects(
            @RequestParam("file") MultipartFile file,
            @RequestParam("academicYear") String academicYear,
            @RequestParam("semester") int semester) {
        return ResponseEntity.ok(attendanceService.importSubjectsFile(file, academicYear, semester));
    }

    @PutMapping("/subjects/faculty")
    public ResponseEntity<Map<String, Object>> assignSubjectFaculty(@RequestBody Map<String, Object> body) {
        String academicYear = String.valueOf(body.getOrDefault("academicYear", "")).trim();
        int semester = body.get("semester") == null ? 0 : Integer.parseInt(String.valueOf(body.get("semester")));
        String subjectName = String.valueOf(body.getOrDefault("subjectName", "")).trim();
        String facultyName = body.get("facultyName") == null ? "" : String.valueOf(body.get("facultyName")).trim();
        String facultyId = body.get("facultyId") == null ? null : String.valueOf(body.get("facultyId")).trim();
        String subjectCode = body.get("subjectCode") == null ? null : String.valueOf(body.get("subjectCode")).trim();
        String subjectShortForm = body.get("subjectShortForm") == null ? null : String.valueOf(body.get("subjectShortForm")).trim();
        if (academicYear.isEmpty() || semester <= 0 || subjectName.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "academicYear, semester, and subjectName are required."));
        }
        SubjectConfig sc = subjectRepo.findByAcademicYearAndSemesterOrderByDisplayOrderAsc(academicYear, semester)
                .stream()
                .filter(s -> s.getSubjectName().equalsIgnoreCase(subjectName))
                .findFirst()
                .orElse(null);
        if (sc == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Subject not found."));
        }
        sc.setFacultyName(facultyName.isEmpty() ? null : facultyName);
        if (facultyId != null) sc.setFacultyId(facultyId.isEmpty() ? null : facultyId);
        if (subjectCode != null) sc.setSubjectCode(subjectCode.isEmpty() ? null : subjectCode);
        if (subjectShortForm != null) sc.setSubjectShortForm(subjectShortForm.isEmpty() ? null : subjectShortForm);
        subjectRepo.save(sc);
        return ResponseEntity.ok(Map.of("message", "Faculty assigned successfully.", "subjectName", sc.getSubjectName(), "facultyName", facultyName));
    }

    @PutMapping("/subjects")
    public ResponseEntity<Map<String, Object>> saveSubjects(@Valid @RequestBody SubjectConfigRequest req) {
        attendanceService.saveSubjects(req.academicYear(), req.semester(), req.subjects());
        return ResponseEntity.ok(Map.of("message", "Subjects saved successfully.", "count", req.subjects().size()));
    }

    @DeleteMapping("/subjects")
    public ResponseEntity<Map<String, String>> clearSubjects(
            @RequestParam String academicYear,
            @RequestParam int semester) {
        attendanceService.saveSubjects(academicYear, semester, List.of());
        return ResponseEntity.ok(Map.of("message", "Subjects cleared."));
    }

    @GetMapping("/attendance/trend")
    public ResponseEntity<List<Map<String, Object>>> getMonthlyTrend(
            @RequestParam(required = false, defaultValue = "All Years") String academicYear) {
        return ResponseEntity.ok(attendanceService.getMonthlyTrend(academicYear));
    }

    @GetMapping("/attendance")
    public ResponseEntity<Map<String, Object>> getMonthlyAttendance(
            @RequestParam int year,
            @RequestParam int month,
            @RequestParam(required = false, defaultValue = "All Years") String academicYear,
            @RequestParam(required = false) Integer semester) {
        return ResponseEntity.ok(attendanceService.getMonthlyView(year, month, academicYear, semester));
    }

    @PostMapping(value = "/attendance/bulk-import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> bulkImportAttendance(
            @RequestParam("file") MultipartFile file,
            @RequestParam("academicYear") String academicYear,
            @RequestParam("semester") int semester,
            @RequestParam("year") int year,
            @RequestParam("month") int month,
            Authentication auth,
            HttpServletRequest http) {
        return ResponseEntity.ok(attendanceService.importAttendanceExcel(
                file, academicYear, semester, year, month, auth.getName(), roleOf(auth), clientIp(http)));
    }

    @GetMapping("/attendance/export")
    public ResponseEntity<byte[]> exportAttendance(
            @RequestParam int year,
            @RequestParam int month,
            @RequestParam(required = false, defaultValue = "All Years") String academicYear,
            @RequestParam(required = false) Integer semester) {
        byte[] bytes = attendanceService.exportMonthlyExcel(year, month, academicYear, semester);
        String filename = "Student_Attendance_" + year + "_" + String.format("%02d", month) + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }

    @GetMapping("/marks")
    public ResponseEntity<List<Map<String, Object>>> getMarks(
            @RequestParam String academicYear,
            @RequestParam int semester) {
        return ResponseEntity.ok(marksService.listByYearSemester(academicYear, semester));
    }

    @PostMapping("/marks")
    public ResponseEntity<Map<String, Object>> saveMark(
            @Valid @RequestBody MarksRequest request,
            Authentication auth,
            HttpServletRequest http) {
        return ResponseEntity.ok(marksService.saveMark(request, auth.getName(), roleOf(auth), clientIp(http)));
    }

    @PostMapping("/marks/batch")
    public ResponseEntity<Map<String, Object>> saveMarksBatch(
            @Valid @RequestBody List<@Valid MarksRequest> requests,
            Authentication auth,
            HttpServletRequest http) {
        int saved = 0;
        for (MarksRequest req : requests) {
            marksService.saveMark(req, auth.getName(), roleOf(auth), clientIp(http));
            saved++;
        }
        return ResponseEntity.ok(Map.of("saved", saved));
    }

    @PostMapping(value = "/marks/bulk-import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> bulkImportMarks(
            @RequestParam("file") MultipartFile file,
            @RequestParam("academicYear") String academicYear,
            @RequestParam("semester") Integer semester,
            @RequestParam(defaultValue = "MID1") String examType,
            Authentication auth,
            HttpServletRequest http) {
        return ResponseEntity.ok(marksService.importMarksExcel(
                file, academicYear, semester, examType, auth.getName(), roleOf(auth), clientIp(http)));
    }

    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/students/final-year")
    public ResponseEntity<Map<String, Object>> deleteFinalYear(Authentication auth, HttpServletRequest http) {
        return ResponseEntity.ok(studentService.deleteByAcademicYear("Final Year", auth.getName(), roleOf(auth), clientIp(http)));
    }

    @PostMapping("/promote")
    public ResponseEntity<Map<String, Object>> promote(
            @Valid @RequestBody PromoteRequest request,
            Authentication auth,
            HttpServletRequest http) {
        return ResponseEntity.ok(studentService.promote(request, auth.getName(), roleOf(auth), clientIp(http)));
    }

    @GetMapping("/reports")
    public ResponseEntity<Map<String, Object>> reports(@RequestParam(required = false) String year) {
        List<StudentResponse> students = studentService.list(year, null);
        long total = students.size();
        double avg = total == 0 ? 0.0 :
                students.stream().mapToDouble(s -> s.overallAttendancePercentage().doubleValue()).average().orElse(0.0);
        long g90 = students.stream().filter(s -> s.overallAttendancePercentage().doubleValue() >= 90).count();
        long g75 = students.stream().filter(s -> {
            double p = s.overallAttendancePercentage().doubleValue();
            return p >= 75 && p < 90;
        }).count();
        long g50 = students.stream().filter(s -> {
            double p = s.overallAttendancePercentage().doubleValue();
            return p >= 50 && p < 75;
        }).count();
        long low = students.stream().filter(s -> s.overallAttendancePercentage().doubleValue() < 50).count();
        List<StudentResponse> shortage = students.stream()
                .filter(s -> s.overallAttendancePercentage().doubleValue() < 75)
                .sorted(Comparator.comparing(StudentResponse::overallAttendancePercentage))
                .toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalStudents", total);
        out.put("averageAttendance", Math.round(avg * 100.0) / 100.0);
        out.put("above75Count", g90 + g75);
        out.put("below75Count", g50 + low);
        out.put("ranges", Map.of("90-100", g90, "75-89", g75, "50-74", g50, "below50", low));
        out.put("shortageStudents", shortage);
        return ResponseEntity.ok(out);
    }

    private String roleOf(Authentication auth) {
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .findFirst().orElse("UNKNOWN").replace("ROLE_", "");
    }

    private String clientIp(HttpServletRequest req) {
        String forwarded = req.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }
}
