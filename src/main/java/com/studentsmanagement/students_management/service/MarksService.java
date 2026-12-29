package com.studentsmanagement.students_management.service;

import com.studentsmanagement.students_management.dto.MarksRequest;
import com.studentsmanagement.students_management.entity.MarksRecord;
import com.studentsmanagement.students_management.entity.Role;
import com.studentsmanagement.students_management.entity.Student;
import com.studentsmanagement.students_management.entity.SubjectConfig;
import com.studentsmanagement.students_management.entity.UserAccount;
import com.studentsmanagement.students_management.exception.ApiException;
import com.studentsmanagement.students_management.repository.MarksRecordRepository;
import com.studentsmanagement.students_management.repository.StudentRepository;
import com.studentsmanagement.students_management.repository.SubjectConfigRepository;
import com.studentsmanagement.students_management.repository.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
@RequiredArgsConstructor
public class MarksService {

    private final MarksRecordRepository marksRepo;
    private final StudentService studentService;
    private final StudentRepository studentRepo;
    private final SubjectConfigRepository subjectRepo;
    private final UserAccountRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    @Transactional
    public Map<String, Object> saveMark(MarksRequest req, String actorId, String actorRole, String ip) {
        Student student = studentService.findByRoll(req.rollNumber());
        MarksRecord record = marksRepo
                .findByStudentIdAndSemesterAndSubjectNameIgnoreCase(student.getId(), req.semester(), req.subjectName().trim())
                .orElseGet(() -> MarksRecord.builder()
                        .student(student)
                        .academicYear(req.academicYear())
                        .semester(req.semester())
                        .subjectName(req.subjectName().trim())
                        .build());

        record.setAcademicYear(req.academicYear());
        record.setMid1Marks(req.mid1Marks());
        record.setMid2Marks(req.mid2Marks());
        record.setInternalMarks(req.internalMarks());
        record.setExternalMarks(req.externalMarks());
        BigDecimal max = req.maxMarks() != null ? req.maxMarks() : BigDecimal.valueOf(100);
        record.setMaxMarks(max);

        BigDecimal total = BigDecimal.ZERO;
        if (req.internalMarks() != null) total = total.add(req.internalMarks());
        if (req.externalMarks() != null) total = total.add(req.externalMarks());
        if (req.internalMarks() == null && req.externalMarks() == null) {
            if (req.mid1Marks() != null) total = total.add(req.mid1Marks());
            if (req.mid2Marks() != null) total = total.add(req.mid2Marks());
        }
        record.setTotalMarks(total);
        record.setGrade(computeGrade(total, max));
        record.setUpdatedBy(actorId);

        MarksRecord saved = marksRepo.save(record);
        auditService.log(actorId, actorRole, "MARKS_SAVED", "STUDENT", student.getRollNumber(),
                req.subjectName() + " S" + req.semester() + " = " + total, ip);
        return toMap(saved);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listByYearSemester(String academicYear, int semester) {
        return marksRepo.findByAcademicYearAndSemesterOrderByStudentRollNumberAscSubjectNameAsc(academicYear, semester)
                .stream().map(this::toMap).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listForStudent(Long studentId) {
        return marksRepo.findByStudentIdOrderBySemesterAscSubjectNameAsc(studentId)
                .stream().map(this::toMap).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> computeStudentRank(Student student, int semester, String examType) {
        List<MarksRecord> all = marksRepo.findByAcademicYearAndSemesterOrderByStudentRollNumberAscSubjectNameAsc(
                student.getAcademicYear(), semester);
        String exam = examType == null ? "MID1" : examType.trim().toUpperCase();
        Map<Long, BigDecimal> totals = new HashMap<>();
        for (MarksRecord m : all) {
            BigDecimal v = switch (exam) {
                case "MID2" -> m.getMid2Marks();
                case "INTERNAL" -> m.getInternalMarks();
                case "EXTERNAL" -> m.getExternalMarks();
                default -> m.getMid1Marks() != null ? m.getMid1Marks() : m.getTotalMarks();
            };
            if (v != null) {
                totals.merge(m.getStudent().getId(), v, BigDecimal::add);
            }
        }
        if (!totals.containsKey(student.getId())) {
            return Map.of("rank", 0, "totalStudents", totals.size());
        }
        BigDecimal myTotal = totals.get(student.getId());
        long higher = totals.values().stream().filter(t -> t.compareTo(myTotal) > 0).count();
        return Map.of("rank", higher + 1, "totalStudents", totals.size());
    }

    private String computeGrade(BigDecimal total, BigDecimal max) {
        if (max.compareTo(BigDecimal.ZERO) <= 0) return "—";
        double pct = total.multiply(BigDecimal.valueOf(100))
                .divide(max, 2, RoundingMode.HALF_UP).doubleValue();
        if (pct >= 90) return "O";
        if (pct >= 80) return "A+";
        if (pct >= 70) return "A";
        if (pct >= 60) return "B+";
        if (pct >= 50) return "B";
        if (pct >= 40) return "C";
        return "F";
    }

    private Map<String, Object> toMap(MarksRecord m) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", m.getId());
        map.put("rollNumber", m.getStudent().getRollNumber());
        map.put("studentName", m.getStudent().getFullName());
        map.put("academicYear", m.getAcademicYear());
        map.put("semester", m.getSemester());
        map.put("subjectName", m.getSubjectName());
        map.put("mid1Marks", m.getMid1Marks());
        map.put("mid2Marks", m.getMid2Marks());
        map.put("internalMarks", m.getInternalMarks());
        map.put("externalMarks", m.getExternalMarks());
        map.put("totalMarks", m.getTotalMarks());
        map.put("maxMarks", m.getMaxMarks());
        map.put("grade", m.getGrade());
        return map;
    }

    @Transactional
    public Map<String, Object> importMarksExcel(
            MultipartFile file, String academicYear, int semester, String examType,
            String actorId, String actorRole, String ip) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose a marks Excel or CSV file.");
        }
        String exam = examType == null ? "MID1" : examType.trim().toUpperCase();
        BigDecimal defaultMax = "EXTERNAL".equals(exam) ? BigDecimal.valueOf(100) : BigDecimal.valueOf(30);

        int updatedStudents = 0, recordsSaved = 0, unmatched = 0;
        DataFormatter fmt = new DataFormatter();
        Set<String> ignoredHeaders = Set.of("sno", "sn", "slno", "admissionnumber", "admissionno",
                "rollnumber", "rollno", "nameofthestudent", "studentname", "name",
                "total", "totalmarks", "percentage", "pct", "grade");

        String fname = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase() : "";
        try (InputStream in = file.getInputStream();
             Workbook wb = fname.endsWith(".csv") ? csvToWorkbook(in) : WorkbookFactory.create(in)) {
            boolean foundSheet = false;
            for (int si = 0; si < wb.getNumberOfSheets(); si++) {
                Sheet sheet = wb.getSheetAt(si);
                int headerIdx = -1, admIdx = -1;
                for (int r = 0; r <= Math.min(20, sheet.getLastRowNum()); r++) {
                    Row row = sheet.getRow(r);
                    if (row == null) continue;
                    for (Cell c : row) {
                        String k = norm(fmt.formatCellValue(c));
                        if (k.equals("admissionnumber") || k.equals("admissionno") || k.equals("rollnumber") || k.equals("rollno")) {
                            headerIdx = r;
                            admIdx = c.getColumnIndex();
                            break;
                        }
                    }
                    if (headerIdx >= 0) break;
                }
                if (headerIdx < 0) continue;

                Row headerRow = sheet.getRow(headerIdx);
                int nameIdx = -1;
                List<Integer> subjCols = new ArrayList<>();
                List<String> subjNames = new ArrayList<>();
                for (Cell c : headerRow) {
                    String raw = fmt.formatCellValue(c).trim();
                    String k = norm(raw);
                    if (k.equals("nameofthestudent") || k.equals("studentname") || k.equals("name")) {
                        nameIdx = c.getColumnIndex();
                    }
                    if (!raw.isEmpty() && !ignoredHeaders.contains(k) && !raw.equals("%")) {
                        subjCols.add(c.getColumnIndex());
                        subjNames.add(raw);
                    }
                }
                if (subjNames.isEmpty()) continue;
                foundSheet = true;

                // Optional MAXIMUM MARKS row right after header
                int startRow = headerIdx + 1;
                Map<String, BigDecimal> maxBySubj = new LinkedHashMap<>();
                Row maybeMaxRow = sheet.getRow(startRow);
                if (maybeMaxRow != null) {
                    String rowText = (fmt.formatCellValue(maybeMaxRow.getCell(0)) + " " + fmt.formatCellValue(maybeMaxRow.getCell(1)) + " " + fmt.formatCellValue(maybeMaxRow.getCell(admIdx))).toUpperCase();
                    if (rowText.contains("MAX")) {
                        for (int i = 0; i < subjCols.size(); i++) {
                            BigDecimal mv = parseDecimalSafe(fmt.formatCellValue(maybeMaxRow.getCell(subjCols.get(i))));
                            maxBySubj.put(subjNames.get(i), mv != null && mv.compareTo(BigDecimal.ZERO) > 0 ? mv : defaultMax);
                        }
                        startRow++;
                    }
                }

                // Ensure subjects exist for this year & semester
                Set<String> existingSubs = new HashSet<>();
                subjectRepo.findByAcademicYearAndSemesterOrderByDisplayOrderAsc(academicYear, semester)
                        .forEach(sc -> existingSubs.add(sc.getSubjectName().toUpperCase()));
                int order = existingSubs.size() + 1;
                for (String sName : subjNames) {
                    if (existingSubs.add(sName.toUpperCase())) {
                        subjectRepo.save(SubjectConfig.builder()
                                .academicYear(academicYear)
                                .semester(semester)
                                .subjectName(sName)
                                .displayOrder(order++)
                                .build());
                    }
                }
                subjectRepo.flush();

                for (int r = startRow; r <= sheet.getLastRowNum(); r++) {
                    Row row = sheet.getRow(r);
                    if (row == null) continue;
                    String admission = fmt.formatCellValue(row.getCell(admIdx)).trim();
                    if (admission.isEmpty() || admission.toUpperCase().startsWith("HOD") || admission.toUpperCase().contains("MAX")) continue;

                    Optional<Student> optStudent = studentRepo.findByRollNumberIgnoreCaseOrAdmissionNumberIgnoreCase(admission, admission);
                    Student student;
                    if (optStudent.isPresent()) {
                        student = optStudent.get();
                    } else {
                        String sName = nameIdx >= 0 ? fmt.formatCellValue(row.getCell(nameIdx)).trim() : "";
                        if (!sName.isEmpty() && admission.matches("^[A-Za-z0-9\\-_]{4,32}$")) {
                            String code = admission.toUpperCase();
                            UserAccount ua = userRepo.findByUserIdIgnoreCase(code).orElseGet(() -> userRepo.save(UserAccount.builder()
                                    .userId(code)
                                    .passwordHash(passwordEncoder.encode("12345678"))
                                    .role(Role.STUDENT)
                                    .fullName(sName)
                                    .department("CSE - Data Science")
                                    .mustChangePassword(true)
                                    .active(true)
                                    .build()));
                            student = studentRepo.save(Student.builder()
                                    .userAccount(ua)
                                    .rollNumber(code)
                                    .admissionNumber(code)
                                    .fullName(sName)
                                    .academicYear(academicYear)
                                    .semester(semester)
                                    .build());
                        } else {
                            unmatched++;
                            continue;
                        }
                    }

                    boolean anyForStudent = false;
                    for (int i = 0; i < subjCols.size(); i++) {
                        String sName = subjNames.get(i);
                        BigDecimal val = parseDecimalSafe(fmt.formatCellValue(row.getCell(subjCols.get(i))));
                        if (val == null) continue;
                        BigDecimal max = maxBySubj.getOrDefault(sName, defaultMax);

                        MarksRecord record = marksRepo
                                .findByStudentIdAndSemesterAndSubjectNameIgnoreCase(student.getId(), semester, sName)
                                .orElseGet(() -> MarksRecord.builder()
                                        .student(student)
                                        .academicYear(academicYear)
                                        .semester(semester)
                                        .subjectName(sName)
                                        .build());

                        record.setAcademicYear(academicYear);
                        switch (exam) {
                            case "MID2" -> record.setMid2Marks(val);
                            case "INTERNAL" -> record.setInternalMarks(val);
                            case "EXTERNAL" -> record.setExternalMarks(val);
                            default -> record.setMid1Marks(val);
                        }
                        record.setMaxMarks(max);

                        BigDecimal total = BigDecimal.ZERO;
                        if (record.getInternalMarks() != null || record.getExternalMarks() != null) {
                            if (record.getInternalMarks() != null) total = total.add(record.getInternalMarks());
                            if (record.getExternalMarks() != null) total = total.add(record.getExternalMarks());
                        } else {
                            if (record.getMid1Marks() != null) total = total.add(record.getMid1Marks());
                            if (record.getMid2Marks() != null) total = total.add(record.getMid2Marks());
                        }
                        record.setTotalMarks(total);
                        record.setGrade(computeGrade(total, max));
                        record.setUpdatedBy(actorId);
                        marksRepo.save(record);
                        recordsSaved++;
                        anyForStudent = true;
                    }
                    if (anyForStudent) updatedStudents++;
                }
            }
            if (!foundSheet) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Could not find header row with Admission No. / Roll No. and subject columns.");
            }
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Could not parse the marks file. Check its format and columns.");
        }

        auditService.log(actorId, actorRole, "MARKS_BULK_IMPORT", "EXCEL",
                academicYear + "-S" + semester, "Students=" + updatedStudents + ", Records=" + recordsSaved + ", Unmatched=" + unmatched, ip);
        return Map.of("updated", updatedStudents, "recordsSaved", recordsSaved, "unmatched", unmatched);
    }

    private Workbook csvToWorkbook(InputStream in) throws Exception {
        XSSFWorkbook wb = new XSSFWorkbook();
        Sheet sheet = wb.createSheet("CSV");
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            int r = 0;
            while ((line = br.readLine()) != null) {
                if (r == 0 && line.startsWith("\uFEFF")) line = line.substring(1);
                Row row = sheet.createRow(r++);
                List<String> cells = new ArrayList<>();
                StringBuilder cur = new StringBuilder();
                boolean inQ = false;
                for (int i = 0; i < line.length(); i++) {
                    char ch = line.charAt(i);
                    if (ch == '"') {
                        if (inQ && i + 1 < line.length() && line.charAt(i + 1) == '"') { cur.append('"'); i++; }
                        else inQ = !inQ;
                    } else if (ch == ',' && !inQ) { cells.add(cur.toString().trim()); cur.setLength(0); }
                    else cur.append(ch);
                }
                cells.add(cur.toString().trim());
                for (int c = 0; c < cells.size(); c++) row.createCell(c).setCellValue(cells.get(c));
            }
        }
        return wb;
    }

    private BigDecimal parseDecimalSafe(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String norm(String s) {
        return s == null ? "" : s.toLowerCase().replaceAll("[^a-z0-9]", "");
    }
}
