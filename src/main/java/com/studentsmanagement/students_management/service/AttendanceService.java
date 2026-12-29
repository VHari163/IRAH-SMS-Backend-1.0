package com.studentsmanagement.students_management.service;

import com.studentsmanagement.students_management.entity.AttendanceRecord;
import com.studentsmanagement.students_management.entity.AttendanceSubjectEntry;
import com.studentsmanagement.students_management.entity.Role;
import com.studentsmanagement.students_management.entity.Student;
import com.studentsmanagement.students_management.entity.SubjectConfig;
import com.studentsmanagement.students_management.entity.UserAccount;
import com.studentsmanagement.students_management.exception.ApiException;
import com.studentsmanagement.students_management.repository.AttendanceRecordRepository;
import com.studentsmanagement.students_management.repository.StudentRepository;
import com.studentsmanagement.students_management.repository.SubjectConfigRepository;
import com.studentsmanagement.students_management.repository.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class AttendanceService {

    private final AttendanceRecordRepository attendanceRepo;
    private final StudentRepository studentRepo;
    private final SubjectConfigRepository subjectRepo;
    private final UserAccountRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    private static final Map<String, Integer> MONTH_MAP = Map.ofEntries(
            Map.entry("JANUARY", 1), Map.entry("JAN", 1),
            Map.entry("FEBRUARY", 2), Map.entry("FEB", 2),
            Map.entry("MARCH", 3), Map.entry("MAR", 3),
            Map.entry("APRIL", 4), Map.entry("APR", 4),
            Map.entry("MAY", 5),
            Map.entry("JUNE", 6), Map.entry("JUN", 6),
            Map.entry("JULY", 7), Map.entry("JUL", 7),
            Map.entry("AUGUST", 8), Map.entry("AUG", 8),
            Map.entry("SEPTEMBER", 9), Map.entry("SEP", 9),
            Map.entry("OCTOBER", 10), Map.entry("OCT", 10),
            Map.entry("NOVEMBER", 11), Map.entry("NOV", 11),
            Map.entry("DECEMBER", 12), Map.entry("DEC", 12)
    );

    private static final Pattern YEAR_PATTERN = Pattern.compile("(20\\d{2})");

    @Transactional(readOnly = true)
    public Map<String, Object> getMonthlyView(int yearNum, int monthNum, String academicYear, Integer semester) {
        String filterYear = (academicYear == null || academicYear.isBlank() || "All Years".equalsIgnoreCase(academicYear))
                ? null : academicYear.trim();
        Integer filterSem = (filterYear == null) ? null : semester;

        List<AttendanceRecord> records = attendanceRepo.findMonthly(yearNum, monthNum, filterYear, filterSem);
        Set<String> subjectNames = new LinkedHashSet<>();
        List<Map<String, Object>> rows = new ArrayList<>();
        double sumPct = 0;
        int below75 = 0;

        for (AttendanceRecord ar : records) {
            Map<String, Integer> subjectPresent = new LinkedHashMap<>();
            Map<String, Integer> subjectTotal = new LinkedHashMap<>();
            for (AttendanceSubjectEntry e : ar.getEntries()) {
                subjectNames.add(e.getSubjectName());
                subjectPresent.put(e.getSubjectName(), e.getPresentClasses());
                subjectTotal.put(e.getSubjectName(), e.getTotalClasses());
            }
            double pct = ar.getPercentage().doubleValue();
            sumPct += pct;
            if (pct < 75.0) below75++;

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("rollNumber", ar.getStudent().getRollNumber());
            row.put("admissionNumber", ar.getStudent().getAdmissionNumber());
            row.put("fullName", ar.getStudent().getFullName());
            row.put("academicYear", ar.getAcademicYear());
            row.put("semester", ar.getSemester());
            row.put("totalPresent", ar.getTotalPresent());
            row.put("totalClasses", ar.getTotalClasses());
            row.put("percentage", ar.getPercentage());
            row.put("subjects", subjectPresent);
            row.put("subjectTotals", subjectTotal);
            rows.add(row);
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("yearNum", yearNum);
        res.put("monthNum", monthNum);
        res.put("academicYear", academicYear == null ? "All Years" : academicYear);
        res.put("semester", semester);
        res.put("subjects", new ArrayList<>(subjectNames));
        res.put("count", rows.size());
        res.put("averagePercentage", rows.isEmpty() ? 0.0 : Math.round((sumPct / rows.size()) * 100.0) / 100.0);
        res.put("below75Count", below75);
        res.put("rows", rows);
        return res;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getMonthlyTrend(String academicYear) {
        String filterYear = (academicYear == null || academicYear.isBlank() || "All Years".equalsIgnoreCase(academicYear))
                ? null : academicYear.trim();
        Map<String, List<Double>> grouped = new LinkedHashMap<>();
        List<AttendanceRecord> all = attendanceRepo.findAll();
        all.sort(Comparator.comparingInt(AttendanceRecord::getYearNum).thenComparingInt(AttendanceRecord::getMonthNum));
        for (AttendanceRecord ar : all) {
            if (filterYear != null && !filterYear.equalsIgnoreCase(ar.getAcademicYear())) continue;
            String key = ar.getYearNum() + "-" + String.format("%02d", ar.getMonthNum());
            grouped.computeIfAbsent(key, k -> new ArrayList<>())
                    .add(ar.getPercentage() == null ? 0.0 : ar.getPercentage().doubleValue());
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (var entry : grouped.entrySet()) {
            String[] parts = entry.getKey().split("-");
            int y = Integer.parseInt(parts[0]), m = Integer.parseInt(parts[1]);
            double avg = entry.getValue().stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
            out.add(Map.of(
                    "year", y,
                    "month", m,
                    "monthName", java.time.Month.of(m).getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH),
                    "averagePercentage", Math.round(avg * 10.0) / 10.0
            ));
        }
        return out.size() > 5 ? out.subList(out.size() - 5, out.size()) : out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getStudentAttendance(Long studentId) {
        List<AttendanceRecord> records = attendanceRepo.findByStudentIdOrderByYearNumAscMonthNumAsc(studentId);
        List<Map<String, Object>> out = new ArrayList<>();
        for (AttendanceRecord ar : records) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("yearNum", ar.getYearNum());
            item.put("monthNum", ar.getMonthNum());
            item.put("academicYear", ar.getAcademicYear());
            item.put("semester", ar.getSemester());
            item.put("totalPresent", ar.getTotalPresent());
            item.put("totalClasses", ar.getTotalClasses());
            item.put("percentage", ar.getPercentage());
            List<Map<String, Object>> entries = new ArrayList<>();
            for (AttendanceSubjectEntry e : ar.getEntries()) {
                entries.add(Map.of(
                        "subjectName", e.getSubjectName(),
                        "presentClasses", e.getPresentClasses(),
                        "totalClasses", e.getTotalClasses()
                ));
            }
            item.put("entries", entries);
            out.add(item);
        }
        return out;
    }

    @Transactional
    public Map<String, Object> importAttendanceExcel(
            MultipartFile file, String academicYear, int semester,
            int fallbackYear, int fallbackMonth, String actorId, String actorRole, String ip) {

        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose an attendance Excel or CSV file.");
        }

        int updated = 0, unmatched = 0, skippedSheets = 0;
        DataFormatter fmt = new DataFormatter();
        Set<String> ignoredHeaders = Set.of("sno", "sn", "slno", "admissionnumber", "admissionno",
                "rollnumber", "rollno", "nameofthestudent", "studentname", "name", "total", "totalclasses", "percentage", "pct");

        String fname = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase() : "";
        try (InputStream in = file.getInputStream();
             Workbook wb = fname.endsWith(".csv") ? csvToWorkbook(in) : WorkbookFactory.create(in)) {
            for (int si = 0; si < wb.getNumberOfSheets(); si++) {
                Sheet sheet = wb.getSheetAt(si);
                String sheetName = sheet.getSheetName();
                if (sheetName.toLowerCase().matches(".*(analysis|summary).*")) {
                    continue;
                }

                int headerIdx = -1;
                int admIdx = -1;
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
                if (headerIdx < 0) {
                    skippedSheets++;
                    continue;
                }

                Row headerRow = sheet.getRow(headerIdx);
                Row totalsRow = sheet.getRow(headerIdx + 1);
                int nameIdx = -1;
                List<Integer> subjCols = new ArrayList<>();
                List<String> subjNames = new ArrayList<>();
                Map<String, Integer> subjTotals = new LinkedHashMap<>();
                int totalClasses = 0;

                for (Cell c : headerRow) {
                    String rawName = fmt.formatCellValue(c).trim();
                    String k = norm(rawName);
                    if (k.equals("nameofthestudent") || k.equals("studentname") || k.equals("name")) {
                        nameIdx = c.getColumnIndex();
                    }
                    if (!rawName.isEmpty() && !ignoredHeaders.contains(k) && !rawName.equals("%")) {
                        subjCols.add(c.getColumnIndex());
                        subjNames.add(rawName);
                        int maxCls = totalsRow != null ? parseIntSafe(fmt.formatCellValue(totalsRow.getCell(c.getColumnIndex()))) : 0;
                        subjTotals.put(rawName, maxCls);
                        totalClasses += maxCls;
                    }
                }
                if (subjNames.isEmpty() || totalClasses <= 0) {
                    skippedSheets++;
                    continue;
                }

                // Sync subject configuration for this academic year & semester
                saveSubjects(academicYear, semester, subjNames);

                int monthNum = detectMonth(sheetName, fallbackMonth);
                int yearNum = detectYear(sheetName, fallbackYear);

                for (int r = headerIdx + 2; r <= sheet.getLastRowNum(); r++) {
                    Row row = sheet.getRow(r);
                    if (row == null) continue;
                    String admission = fmt.formatCellValue(row.getCell(admIdx)).trim();
                    if (admission.isEmpty() || admission.toUpperCase().startsWith("HOD")) continue;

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

                    AttendanceRecord ar = attendanceRepo
                            .findByStudentIdAndSemesterAndYearNumAndMonthNum(student.getId(), semester, yearNum, monthNum)
                            .orElseGet(() -> AttendanceRecord.builder()
                                    .student(student)
                                    .academicYear(academicYear)
                                    .semester(semester)
                                    .yearNum(yearNum)
                                    .monthNum(monthNum)
                                    .build());

                    ar.getEntries().clear();
                    int presentSum = 0;
                    for (int i = 0; i < subjCols.size(); i++) {
                        String sName = subjNames.get(i);
                        int p = parseIntSafe(fmt.formatCellValue(row.getCell(subjCols.get(i))));
                        int t = subjTotals.getOrDefault(sName, 0);
                        presentSum += p;
                        ar.getEntries().add(AttendanceSubjectEntry.builder()
                                .attendanceRecord(ar)
                                .subjectName(sName)
                                .presentClasses(p)
                                .totalClasses(t)
                                .build());
                    }

                    ar.setTotalPresent(presentSum);
                    ar.setTotalClasses(totalClasses);
                    BigDecimal pct = BigDecimal.valueOf(presentSum)
                            .multiply(BigDecimal.valueOf(100))
                            .divide(BigDecimal.valueOf(totalClasses), 2, RoundingMode.HALF_UP);
                    if (pct.compareTo(BigDecimal.valueOf(100)) > 0) pct = BigDecimal.valueOf(100);
                    ar.setPercentage(pct);
                    ar.setUpdatedBy(actorId);
                    attendanceRepo.save(ar);
                    updated++;
                }
            }
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Could not parse the attendance workbook.");
        }

        if (updated == 0 && unmatched == 0 && skippedSheets > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "No valid attendance sheet found. Ensure the file has an 'Admission No.' / 'Roll No.' header row and a 'TOTAL NO. OF CLASSES' row with > 0 classes.");
        }

        auditService.log(actorId, actorRole, "ATTENDANCE_BULK_IMPORT", "EXCEL",
                academicYear + "-S" + semester, "Updated=" + updated + ", Unmatched=" + unmatched, ip);
        return Map.of("updated", updated, "unmatched", unmatched, "skippedSheets", skippedSheets);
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
                List<String> cells = parseCsvLine(line);
                for (int c = 0; c < cells.size(); c++) {
                    row.createCell(c).setCellValue(cells.get(c));
                }
            }
        }
        return wb;
    }

    private List<String> parseCsvLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cur.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (ch == ',' && !inQuotes) {
                out.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(ch);
            }
        }
        out.add(cur.toString().trim());
        return out;
    }

    @Transactional(readOnly = true)
    public byte[] exportMonthlyExcel(int yearNum, int monthNum, String academicYear, Integer semester) {
        Map<String, Object> data = getMonthlyView(yearNum, monthNum, academicYear, semester);
        @SuppressWarnings("unchecked")
        List<String> subjects = (List<String>) data.get("subjects");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) data.get("rows");

        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet ws = wb.createSheet("Student Attendance");
            int lastCol = Math.max(4, subjects.size() + 4);

            ws.createRow(0).createCell(0).setCellValue("MOTHER THERESA INSTITUTE OF ENGINEERING & TECHNOLOGY");
            ws.createRow(1).createCell(0).setCellValue("COLLEGE CODE: HR | CSE - DATA SCIENCE");
            ws.createRow(2).createCell(0).setCellValue("Attendance Report — " + yearNum + "-" + String.format("%02d", monthNum));
            for (int r = 0; r <= 2; r++) {
                ws.addMergedRegion(new CellRangeAddress(r, r, 0, lastCol));
            }

            Row hdr = ws.createRow(4);
            int c = 0;
            hdr.createCell(c++).setCellValue("S.NO");
            hdr.createCell(c++).setCellValue("Admission Number");
            hdr.createCell(c++).setCellValue("NAME OF THE STUDENT");
            for (String s : subjects) hdr.createCell(c++).setCellValue(s);
            hdr.createCell(c++).setCellValue("TOTAL");
            hdr.createCell(c).setCellValue("%");

            int rIdx = 5;
            int sno = 1;
            for (Map<String, Object> r : rows) {
                Row er = ws.createRow(rIdx++);
                int col = 0;
                er.createCell(col++).setCellValue(sno++);
                er.createCell(col++).setCellValue(String.valueOf(r.get("admissionNumber")));
                er.createCell(col++).setCellValue(String.valueOf(r.get("fullName")));
                @SuppressWarnings("unchecked")
                Map<String, Integer> subjMap = (Map<String, Integer>) r.get("subjects");
                for (String s : subjects) er.createCell(col++).setCellValue(subjMap.getOrDefault(s, 0));
                er.createCell(col++).setCellValue(((Number) r.get("totalPresent")).intValue());
                er.createCell(col).setCellValue(((Number) r.get("percentage")).doubleValue());
            }

            Sheet wa = wb.createSheet("Analysis");
            wa.createRow(0).createCell(0).setCellValue("List of Students with Attendance Shortage (Below 75%)");
            Row ah = wa.createRow(2);
            ah.createCell(0).setCellValue("S.No");
            ah.createCell(1).setCellValue("Admission Number");
            ah.createCell(2).setCellValue("Name");
            ah.createCell(3).setCellValue("Attendance %");
            int ar = 3, asno = 1;
            for (Map<String, Object> r : rows) {
                double pct = ((Number) r.get("percentage")).doubleValue();
                if (pct < 75.0) {
                    Row er = wa.createRow(ar++);
                    er.createCell(0).setCellValue(asno++);
                    er.createCell(1).setCellValue(String.valueOf(r.get("admissionNumber")));
                    er.createCell(2).setCellValue(String.valueOf(r.get("fullName")));
                    er.createCell(3).setCellValue(pct);
                }
            }

            wb.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not generate Excel report.");
        }
    }

    @Transactional
    public void saveSubjects(String academicYear, int semester, List<String> names) {
        Map<String, SubjectConfig> existingMeta = new HashMap<>();
        for (SubjectConfig old : subjectRepo.findByAcademicYearAndSemesterOrderByDisplayOrderAsc(academicYear, semester)) {
            existingMeta.put(old.getSubjectName().trim().toUpperCase(), old);
        }
        subjectRepo.deleteByAcademicYearAndSemester(academicYear, semester);
        subjectRepo.flush();
        int order = 1;
        Set<String> seen = new LinkedHashSet<>();
        for (String n : names) {
            String clean = n == null ? "" : n.trim();
            if (!clean.isEmpty() && seen.add(clean.toUpperCase())) {
                SubjectConfig prev = existingMeta.get(clean.toUpperCase());
                subjectRepo.save(SubjectConfig.builder()
                        .academicYear(academicYear)
                        .semester(semester)
                        .subjectCode(prev != null ? prev.getSubjectCode() : null)
                        .subjectShortForm(prev != null ? prev.getSubjectShortForm() : null)
                        .subjectName(clean)
                        .facultyName(prev != null ? prev.getFacultyName() : null)
                        .facultyId(prev != null ? prev.getFacultyId() : null)
                        .displayOrder(order++)
                        .build());
            }
        }
    }

    @Transactional
    public Map<String, Object> upsertSubjectItem(String academicYear, int semester,
                                                 String subjectCode, String subjectShortForm,
                                                 String subjectName, String facultyName, String facultyId) {
        String cleanName = subjectName == null ? "" : subjectName.trim();
        if (cleanName.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Subject name is required.");
        }
        List<SubjectConfig> list = subjectRepo.findByAcademicYearAndSemesterOrderByDisplayOrderAsc(academicYear, semester);
        SubjectConfig sc = list.stream()
                .filter(s -> s.getSubjectName().equalsIgnoreCase(cleanName))
                .findFirst()
                .orElseGet(() -> SubjectConfig.builder()
                        .academicYear(academicYear)
                        .semester(semester)
                        .subjectName(cleanName)
                        .displayOrder(list.size() + 1)
                        .build());
        if (subjectCode != null) sc.setSubjectCode(subjectCode.trim().isEmpty() ? null : subjectCode.trim());
        if (subjectShortForm != null) sc.setSubjectShortForm(subjectShortForm.trim().isEmpty() ? null : subjectShortForm.trim());
        if (facultyName != null) sc.setFacultyName(facultyName.trim().isEmpty() ? null : facultyName.trim());
        if (facultyId != null) sc.setFacultyId(facultyId.trim().isEmpty() ? null : facultyId.trim());
        SubjectConfig saved = subjectRepo.save(sc);
        return Map.of(
                "subjectCode", saved.getSubjectCode() == null ? "" : saved.getSubjectCode(),
                "subjectShortForm", saved.getSubjectShortForm() == null ? "" : saved.getSubjectShortForm(),
                "subjectName", saved.getSubjectName(),
                "facultyName", saved.getFacultyName() == null ? "" : saved.getFacultyName(),
                "facultyId", saved.getFacultyId() == null ? "" : saved.getFacultyId()
        );
    }

    @Transactional
    public Map<String, Object> updateSubjectItem(String academicYear, int semester, String originalSubjectName,
                                                 String subjectCode, String subjectShortForm,
                                                 String subjectName, String facultyName, String facultyId) {
        String lookup = (originalSubjectName == null || originalSubjectName.isBlank()) ? subjectName : originalSubjectName;
        if (lookup == null || lookup.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Original subject name is required.");
        }
        String newName = (subjectName == null || subjectName.isBlank()) ? lookup.trim() : subjectName.trim();
        SubjectConfig sc = subjectRepo.findByAcademicYearAndSemesterOrderByDisplayOrderAsc(academicYear, semester)
                .stream()
                .filter(s -> s.getSubjectName().equalsIgnoreCase(lookup.trim()))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Subject not found."));
        sc.setSubjectName(newName);
        if (subjectCode != null) sc.setSubjectCode(subjectCode.trim().isEmpty() ? null : subjectCode.trim());
        if (subjectShortForm != null) sc.setSubjectShortForm(subjectShortForm.trim().isEmpty() ? null : subjectShortForm.trim());
        if (facultyName != null) sc.setFacultyName(facultyName.trim().isEmpty() ? null : facultyName.trim());
        if (facultyId != null) sc.setFacultyId(facultyId.trim().isEmpty() ? null : facultyId.trim());
        SubjectConfig saved = subjectRepo.save(sc);
        return Map.of(
                "subjectCode", saved.getSubjectCode() == null ? "" : saved.getSubjectCode(),
                "subjectShortForm", saved.getSubjectShortForm() == null ? "" : saved.getSubjectShortForm(),
                "subjectName", saved.getSubjectName(),
                "facultyName", saved.getFacultyName() == null ? "" : saved.getFacultyName(),
                "facultyId", saved.getFacultyId() == null ? "" : saved.getFacultyId()
        );
    }

    @Transactional
    public void deleteSubjectItem(String academicYear, int semester, String subjectName) {
        if (subjectName == null || subjectName.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Subject name is required.");
        }
        SubjectConfig sc = subjectRepo.findByAcademicYearAndSemesterOrderByDisplayOrderAsc(academicYear, semester)
                .stream()
                .filter(s -> s.getSubjectName().equalsIgnoreCase(subjectName.trim()))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Subject not found."));
        subjectRepo.delete(sc);
        subjectRepo.flush();
    }

    @Transactional
    public Map<String, Object> importSubjectsFile(MultipartFile file, String academicYear, int semester) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose a subjects Excel or CSV file.");
        }
        int savedCount = 0;
        DataFormatter fmt = new DataFormatter();
        String fname = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase() : "";
        try (InputStream in = file.getInputStream();
             Workbook wb = fname.endsWith(".csv") ? csvToWorkbook(in) : WorkbookFactory.create(in)) {
            Sheet sheet = wb.getSheetAt(0);
            int headerIdx = -1;
            int codeCol = -1, shortCol = -1, nameCol = -1, facCol = -1, facIdCol = -1;
            for (int r = 0; r <= Math.min(15, sheet.getLastRowNum()); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                int tc = -1, ts = -1, tn = -1, tf = -1, ti = -1;
                for (Cell c : row) {
                    String k = norm(fmt.formatCellValue(c));
                    if (k.contains("subjectcode") || k.equals("code")) tc = c.getColumnIndex();
                    else if (k.contains("shortform") || k.contains("short")) ts = c.getColumnIndex();
                    else if (k.contains("subjectname") || k.equals("subject") || k.equals("name")) tn = c.getColumnIndex();
                    else if (k.contains("facultyid") || k.equals("facid") || k.equals("empid")) ti = c.getColumnIndex();
                    else if (k.contains("nameofthefaculty") || k.contains("facultyname") || k.equals("faculty")) tf = c.getColumnIndex();
                }
                if (tn >= 0) {
                    headerIdx = r;
                    codeCol = tc; shortCol = ts; nameCol = tn; facCol = tf; facIdCol = ti;
                    break;
                }
            }
            if (headerIdx < 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Could not find header row with SUBJECT NAME column.");
            }
            String lastCode = "";
            for (int r = headerIdx + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                String sName = fmt.formatCellValue(row.getCell(nameCol)).trim();
                if (sName.isEmpty()) continue;
                String code = codeCol >= 0 ? fmt.formatCellValue(row.getCell(codeCol)).trim() : "";
                if (!code.isEmpty()) lastCode = code;
                else if (codeCol >= 0 && !lastCode.isEmpty()) {
                    // Only carry forward merged code when subject is part of a merged group (like 25MTPSC401)
                    if (sName.matches("(?i)(TECHNICAL|APTITUDE|REASONING|COMMUNICATION)")) code = lastCode;
                }
                String sShort = shortCol >= 0 ? fmt.formatCellValue(row.getCell(shortCol)).trim() : "";
                String facName = facCol >= 0 ? fmt.formatCellValue(row.getCell(facCol)).trim() : "";
                String facId = facIdCol >= 0 ? fmt.formatCellValue(row.getCell(facIdCol)).trim() : "";
                upsertSubjectItem(academicYear, semester, code, sShort, sName, facName, facId);
                savedCount++;
            }
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Could not parse the subjects file. Check its format and columns.");
        }
        return Map.of("saved", savedCount);
    }

    private int detectMonth(String sheetName, int fallback) {
        String upper = sheetName.toUpperCase();
        for (var e : MONTH_MAP.entrySet()) {
            if (upper.contains(e.getKey())) return e.getValue();
        }
        return fallback;
    }

    private int detectYear(String sheetName, int fallback) {
        Matcher m = YEAR_PATTERN.matcher(sheetName);
        return m.find() ? Integer.parseInt(m.group(1)) : fallback;
    }

    private int parseIntSafe(String raw) {
        if (raw == null || raw.isBlank()) return 0;
        try {
            return (int) Math.round(Double.parseDouble(raw.trim()));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private String norm(String s) {
        return s == null ? "" : s.toLowerCase().replaceAll("[^a-z0-9]", "");
    }
}
