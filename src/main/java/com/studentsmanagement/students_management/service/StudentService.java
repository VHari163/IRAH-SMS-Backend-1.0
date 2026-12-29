package com.studentsmanagement.students_management.service;

import com.studentsmanagement.students_management.dto.PromoteRequest;
import com.studentsmanagement.students_management.dto.StudentRequest;
import com.studentsmanagement.students_management.dto.StudentResponse;
import com.studentsmanagement.students_management.entity.*;
import com.studentsmanagement.students_management.exception.ApiException;
import com.studentsmanagement.students_management.repository.AcademicHistoryRepository;
import com.studentsmanagement.students_management.repository.AttendanceRecordRepository;
import com.studentsmanagement.students_management.repository.StudentRepository;
import com.studentsmanagement.students_management.repository.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.util.*;

@Service
@RequiredArgsConstructor
public class StudentService {

    private final StudentRepository studentRepo;
    private final UserAccountRepository userRepo;
    private final AttendanceRecordRepository attendanceRepo;
    private final AcademicHistoryRepository historyRepo;
    private final PasswordEncoder passwordEncoder;
    private final PhotoStorageService photoStorage;
    private final AuditService auditService;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String TEMP_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789@#$";

    @Transactional(readOnly = true)
    public List<StudentResponse> list(String academicYear, String query) {
        return list(academicYear, null, null, query);
    }

    @Transactional(readOnly = true)
    public List<StudentResponse> list(String academicYear, String admissionCategory, String residenceType, String query) {
        String normalizedYear = (academicYear == null || academicYear.isBlank() || academicYear.equalsIgnoreCase("All Years"))
                ? null : academicYear.trim();
        String normalizedCat = (admissionCategory == null || admissionCategory.isBlank() || admissionCategory.equalsIgnoreCase("All"))
                ? null : normalizeCategory(admissionCategory);
        String normalizedRes = (residenceType == null || residenceType.isBlank() || residenceType.equalsIgnoreCase("All"))
                ? null : normalizeResidence(residenceType);
        String normalizedQuery = (query == null || query.isBlank()) ? null : query.trim();
        return studentRepo.search(normalizedYear, normalizedCat, normalizedRes, normalizedQuery).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public StudentResponse getByRollNumber(String rollNumber) {
        Student s = findByRoll(rollNumber);
        return toResponse(s);
    }

    @Transactional
    public StudentResponse upsert(StudentRequest req, String actorId, String actorRole, String ip) {
        Optional<Student> existing = studentRepo.findByRollNumberIgnoreCaseOrAdmissionNumberIgnoreCase(
                req.rollNumber().trim(), req.admissionNumber().trim());

        Student student;
        boolean created = existing.isEmpty();
        if (existing.isPresent()) {
            student = existing.get();
        } else {
            String rollUpper = req.rollNumber().trim().toUpperCase();
            UserAccount ua = userRepo.findByUserIdIgnoreCase(rollUpper).orElseGet(() -> userRepo.save(UserAccount.builder()
                    .userId(rollUpper)
                    .email(blankToNull(req.email()))
                    .passwordHash(passwordEncoder.encode("12345678"))
                    .role(Role.STUDENT)
                    .fullName(req.fullName().trim())
                    .department("CSE - Data Science")
                    .mustChangePassword(true)
                    .active(true)
                    .build()));
            student = new Student();
            student.setUserAccount(ua);
        }

        student.setRollNumber(req.rollNumber().trim().toUpperCase());
        student.setAdmissionNumber(req.admissionNumber().trim().toUpperCase());
        student.setFullName(req.fullName().trim());
        student.setAcademicYear(req.academicYear().trim());
        student.setSemester(req.semester());
        student.setAcademicSession(req.academicSession() == null || req.academicSession().isBlank()
                ? (student.getAcademicSession() != null ? student.getAcademicSession() : "2024-25")
                : req.academicSession().trim());

        // On update, preserve existing non-empty fields if the incoming value is blank (e.g. partial Excel re-upload)
        if (blankToNull(req.dateOfBirth()) != null) student.setDateOfBirth(blankToNull(req.dateOfBirth()));
        if (blankToNull(req.bloodGroup()) != null) student.setBloodGroup(blankToNull(req.bloodGroup()));
        if (blankToNull(req.email()) != null) student.setEmail(blankToNull(req.email()));
        if (blankToNull(req.mobile()) != null) student.setMobile(blankToNull(req.mobile()));
        if (blankToNull(req.fatherName()) != null) student.setFatherName(blankToNull(req.fatherName()));
        if (blankToNull(req.fatherMobile()) != null) student.setFatherMobile(blankToNull(req.fatherMobile()));
        if (blankToNull(req.motherName()) != null) student.setMotherName(blankToNull(req.motherName()));
        if (blankToNull(req.motherMobile()) != null) student.setMotherMobile(blankToNull(req.motherMobile()));
        if (normalizeCategory(req.admissionCategory()) != null) student.setAdmissionCategory(normalizeCategory(req.admissionCategory()));
        if (normalizeResidence(req.residenceType()) != null) student.setResidenceType(normalizeResidence(req.residenceType()));

        UserAccount ua = student.getUserAccount();
        ua.setFullName(student.getFullName());
        ua.setEmail(student.getEmail());
        userRepo.save(ua);

        Student saved = studentRepo.save(student);
        auditService.log(actorId, actorRole, created ? "STUDENT_CREATED" : "STUDENT_UPDATED",
                "STUDENT", saved.getRollNumber(), saved.getFullName(), ip);
        return toResponse(saved);
    }

    @Transactional
    public void resetStudentPassword(String rollNumber, String newPassword, String actorId, String actorRole, String ip) {
        if (newPassword == null || newPassword.length() < 8) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password must be at least 8 characters.");
        }
        Student s = findByRoll(rollNumber);
        UserAccount ua = s.getUserAccount();
        ua.setPasswordHash(passwordEncoder.encode(newPassword));
        ua.setMustChangePassword(true);
        ua.setFailedAttempts(0);
        ua.setLockedUntil(null);
        userRepo.save(ua);
        auditService.log(actorId, actorRole, "STUDENT_PASSWORD_RESET", "STUDENT", s.getRollNumber(), "Reset by staff", ip);
    }

    @Transactional
    public StudentResponse updatePhoto(String rollNumber, MultipartFile file, String actorId, String actorRole, String ip) {
        Student s = findByRoll(rollNumber);
        String stored = photoStorage.store(file, s.getPhotoPath());
        s.setPhotoPath(stored);
        s.getUserAccount().setPhotoPath(stored);
        userRepo.save(s.getUserAccount());
        studentRepo.save(s);
        auditService.log(actorId, actorRole, "STUDENT_PHOTO_UPDATED", "STUDENT", s.getRollNumber(), "Updated photo", ip);
        return toResponse(s);
    }

    @Transactional
    public Map<String, Object> promote(PromoteRequest req, String actorId, String actorRole, String ip) {
        int promoted = 0;
        for (String roll : req.rollNumbers()) {
            Student s = findByRoll(roll.trim());
            BigDecimal currentPct = computeOverallAttendance(s.getId());
            historyRepo.save(AcademicHistory.builder()
                    .student(s)
                    .fromYear(s.getAcademicYear())
                    .fromSemester(s.getSemester())
                    .toYear(req.targetYear())
                    .toSemester(req.targetSemester())
                    .attendancePercentage(currentPct)
                    .promotedBy(actorId)
                    .build());
            s.setAcademicYear(req.targetYear());
            s.setSemester(req.targetSemester());
            studentRepo.save(s);
            promoted++;
        }
        auditService.log(actorId, actorRole, "STUDENTS_PROMOTED", "BATCH", req.targetYear() + "-S" + req.targetSemester(),
                "Promoted " + promoted + " students", ip);
        return Map.of("promoted", promoted, "targetYear", req.targetYear(), "targetSemester", req.targetSemester());
    }

    @Transactional
    public Map<String, Object> deleteByAcademicYear(String academicYear, String actorId, String actorRole, String ip) {
        List<Student> list = studentRepo.findByAcademicYearOrderByRollNumberAsc(academicYear);
        int count = list.size();
        for (Student s : list) {
            photoStorage.deleteQuietly(s.getPhotoPath());
            UserAccount ua = s.getUserAccount();
            studentRepo.delete(s);
            if (ua != null) {
                userRepo.delete(ua);
            }
        }
        auditService.log(actorId, actorRole, "STUDENTS_BULK_DELETED", "YEAR", academicYear, "Deleted " + count + " records", ip);
        return Map.of("deleted", count, "academicYear", academicYear);
    }

    @Transactional
    public Map<String, Object> importStudentsFromExcel(MultipartFile file, String academicYear, Integer semester,
                                                       String actorId, String actorRole, String ip) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose an Excel file.");
        }
        int added = 0, updated = 0, skipped = 0;
        DataFormatter fmt = new DataFormatter();
        try (InputStream in = file.getInputStream(); Workbook wb = WorkbookFactory.create(in)) {
            Sheet sheet = wb.getSheetAt(0);
            int headerRowIdx = -1;
            Map<String, Integer> colMap = new HashMap<>();

            for (int r = 0; r <= Math.min(15, sheet.getLastRowNum()); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                Map<String, Integer> candidate = new HashMap<>();
                for (Cell cell : row) {
                    String key = norm(fmt.formatCellValue(cell));
                    if (!key.isEmpty()) candidate.put(key, cell.getColumnIndex());
                }
                if (candidate.containsKey("admissionnumber") || candidate.containsKey("rollnumber") || candidate.containsKey("rollno")) {
                    headerRowIdx = r;
                    colMap = candidate;
                    break;
                }
            }
            if (headerRowIdx < 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Could not find header row with Roll Number / Admission Number.");
            }

            for (int r = headerRowIdx + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                String adm = getCell(fmt, row, colMap, "admissionnumber", "admissionno", "rollnumber", "rollno");
                String roll = getCell(fmt, row, colMap, "rollnumber", "rollno", "admissionnumber", "admissionno");
                String name = getCell(fmt, row, colMap, "studentname", "nameofthestudent", "name");
                if (adm.isEmpty() || name.isEmpty()) {
                    skipped++;
                    continue;
                }
                String email = getCell(fmt, row, colMap, "email", "emailid");
                String mobile = getCell(fmt, row, colMap, "mobile", "mobilenumber");
                String fatherMobile = getCell(fmt, row, colMap, "fathermobile");
                String motherMobile = getCell(fmt, row, colMap, "mothermobile");
                String dob = getCell(fmt, row, colMap, "dob", "dateofbirth");
                String bloodGroup = getCell(fmt, row, colMap, "bloodgroup");
                String fatherName = getCell(fmt, row, colMap, "fathername");
                String motherName = getCell(fmt, row, colMap, "mothername");
                String rawCat = getCell(fmt, row, colMap,
                        "admissioncategory", "admissionquota", "quota", "category", "seatcategory", "seatquota",
                        "admissiontype", "typeofseatallotted", "seatallotted", "seattype");
                String rawRes = getCell(fmt, row, colMap,
                        "residencetype", "residence", "hostellerdayscholar", "hostel",
                        "accommodation", "mentiontheaccommodation", "accommodationtype");

                // Handle swapped columns gracefully (e.g. "TYPE OF SEAT ALLOTTED" holding DAY SCHOLAR/HOSTEL
                // and "MENTION THE ACCOMMODATION" holding CONVENOR/MANAGEMENT)
                String catLow = rawCat.trim().toLowerCase();
                String resLow = rawRes.trim().toLowerCase();
                boolean catLooksLikeRes = catLow.startsWith("hos") || catLow.startsWith("day");
                boolean resLooksLikeCat = resLow.startsWith("con") || resLow.startsWith("man");
                if (catLooksLikeRes || resLooksLikeCat) {
                    String tmp = rawCat;
                    rawCat = rawRes;
                    rawRes = tmp;
                }

                String admissionCategory = normalizeCategory(rawCat);
                String residenceType = normalizeResidence(rawRes);

                boolean existed = studentRepo.findByRollNumberIgnoreCaseOrAdmissionNumberIgnoreCase(roll, adm).isPresent();
                upsert(new StudentRequest(roll, adm, name, academicYear, semester, "2024-25",
                        email, mobile, fatherMobile, motherMobile, dob, bloodGroup, fatherName, motherName,
                        admissionCategory, residenceType),
                        actorId, actorRole, ip);
                if (existed) updated++; else added++;
            }
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Could not read the Excel file. Check its format and columns.");
        }
        auditService.log(actorId, actorRole, "STUDENTS_BULK_IMPORT", "EXCEL", academicYear,
                "Added=" + added + ", Updated=" + updated + ", Skipped=" + skipped, ip);
        return Map.of("added", added, "updated", updated, "skipped", skipped);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> dashboardStats() {
        List<Student> all = studentRepo.findAll();
        long total = all.size();
        long secondYear = all.stream().filter(s -> "Second Year".equals(s.getAcademicYear())).count();
        long thirdYear = all.stream().filter(s -> "Third Year".equals(s.getAcademicYear())).count();
        long finalYear = all.stream().filter(s -> "Final Year".equals(s.getAcademicYear())).count();

        double sumPct = 0;
        long below75 = 0;
        long withAttendance = 0;
        for (Student s : all) {
            List<AttendanceRecord> recs = attendanceRepo.findByStudentIdOrderByYearNumAscMonthNumAsc(s.getId());
            int totalClasses = recs.stream().mapToInt(AttendanceRecord::getTotalClasses).sum();
            if (totalClasses <= 0) continue; // Skip students with no uploaded attendance yet
            int present = recs.stream().mapToInt(AttendanceRecord::getTotalPresent).sum();
            double pct = (present * 100.0) / totalClasses;
            sumPct += pct;
            withAttendance++;
            if (pct < 75.0) below75++;
        }
        double avg = withAttendance > 0 ? Math.round((sumPct / withAttendance) * 100.0) / 100.0 : 0.0;

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("totalStudents", total);
        res.put("secondYear", secondYear);
        res.put("thirdYear", thirdYear);
        res.put("finalYear", finalYear);
        res.put("averageAttendance", avg);
        res.put("below75Count", below75);
        res.put("atRiskCount", below75);
        res.put("withAttendanceCount", withAttendance);
        res.put("minimumPolicy", 75);
        return res;
    }

    public Student findByRoll(String rollNumber) {
        return studentRepo.findByRollNumberIgnoreCase(rollNumber.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Student not found."));
    }

    public BigDecimal computeOverallAttendance(Long studentId) {
        List<AttendanceRecord> records = attendanceRepo.findByStudentIdOrderByYearNumAscMonthNumAsc(studentId);
        if (records.isEmpty()) return BigDecimal.ZERO;
        int present = records.stream().mapToInt(AttendanceRecord::getTotalPresent).sum();
        int total = records.stream().mapToInt(AttendanceRecord::getTotalClasses).sum();
        if (total == 0) return BigDecimal.ZERO;
        return BigDecimal.valueOf(present)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }

    @Transactional
    public StudentResponse updateContact(String rollNumber, String email, String mobile) {
        Student student = findByRoll(rollNumber);
        String cleanEmail = blankToNull(email);
        if (cleanEmail != null) {
            cleanEmail = cleanEmail.replaceAll("[<>\\r\\n\\t]", "").trim();
            if (!cleanEmail.matches("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$") || cleanEmail.length() > 150) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Please enter a valid email address.");
            }
        }
        String cleanMobile = blankToNull(mobile);
        if (cleanMobile != null) {
            cleanMobile = cleanMobile.replaceAll("[\\s\\-+()]", "");
            if (!cleanMobile.matches("^\\d{10,15}$")) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Please enter a valid 10–15 digit mobile number.");
            }
        }
        student.setEmail(cleanEmail);
        student.setMobile(cleanMobile);
        UserAccount ua = student.getUserAccount();
        ua.setEmail(student.getEmail());
        userRepo.save(ua);
        return toResponse(studentRepo.save(student));
    }

    public StudentResponse toResponse(Student s) {
        boolean hasPhoto = s.getPhotoPath() != null && !s.getPhotoPath().isBlank();
        String photoUrl = hasPhoto ? "/api/photos/students/" + s.getRollNumber() : null;
        return new StudentResponse(
                s.getId(),
                s.getRollNumber(),
                s.getAdmissionNumber(),
                s.getFullName(),
                s.getDateOfBirth(),
                s.getBloodGroup(),
                s.getAcademicYear(),
                s.getSemester(),
                s.getAcademicSession(),
                s.getDepartment(),
                s.getAdmissionCategory(),
                s.getResidenceType(),
                s.getEmail(),
                s.getMobile(),
                s.getFatherName(),
                s.getFatherMobile(),
                s.getMotherName(),
                s.getMotherMobile(),
                hasPhoto,
                photoUrl,
                computeOverallAttendance(s.getId()),
                s.getUserAccount() != null && !s.getUserAccount().isMustChangePassword()
        );
    }

    private String normalizeCategory(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.trim().toLowerCase();
        if (s.startsWith("con")) return "Convener";
        if (s.startsWith("man")) return "Management";
        return raw.trim();
    }

    private String normalizeResidence(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.trim().toLowerCase();
        if (s.startsWith("hos")) return "Hosteller";
        if (s.startsWith("day")) return "Day Scholar";
        return raw.trim();
    }

    private String norm(String s) {
        return s == null ? "" : s.toLowerCase().replaceAll("[^a-z0-9]", "");
    }

    private String getCell(DataFormatter fmt, Row row, Map<String, Integer> map, String... keys) {
        for (String k : keys) {
            Integer idx = map.get(k);
            if (idx != null) {
                String v = fmt.formatCellValue(row.getCell(idx)).trim();
                if (!v.isEmpty()) return v;
            }
        }
        return "";
    }

    private String blankToNull(String v) {
        return (v == null || v.isBlank()) ? null : v.trim();
    }

    private String generateTempPassword() {
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(TEMP_CHARS.charAt(RANDOM.nextInt(TEMP_CHARS.length())));
        }
        return sb.toString();
    }
}
