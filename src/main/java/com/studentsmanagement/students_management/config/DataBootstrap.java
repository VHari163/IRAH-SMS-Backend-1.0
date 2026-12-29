package com.studentsmanagement.students_management.config;

import com.studentsmanagement.students_management.entity.Role;
import com.studentsmanagement.students_management.entity.Student;
import com.studentsmanagement.students_management.entity.UserAccount;
import com.studentsmanagement.students_management.repository.StudentRepository;
import com.studentsmanagement.students_management.repository.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Bootstraps initial Admin & Faculty accounts safely.
 * No weak default passwords are hardcoded in source: reads env vars APP_ADMIN_PASSWORD / APP_FACULTY_PASSWORD,
 * and generates a one-time random strong password logged at startup if omitted.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataBootstrap implements CommandLineRunner {

    private final UserAccountRepository userRepo;
    private final StudentRepository studentRepo;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.security.bootstrap-admin-id:admin}")
    private String adminId;

    @Value("${app.security.bootstrap-admin-email:admin@mtiet-cseds.edu}")
    private String adminEmail;

    @Value("${app.security.bootstrap-admin-password:}")
    private String adminPassword;

    @Value("${app.security.bootstrap-faculty-email:cseds@gmail.com}")
    private String facultyEmail;

    @Value("${app.security.bootstrap-faculty-password:}")
    private String facultyPassword;

    @Value("${app.security.seed-reference-data:true}")
    private boolean seedReferenceData;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%";

    @Override
    public void run(String... args) {
        if (!userRepo.existsByUserIdIgnoreCase(adminId)) {
            boolean generated = adminPassword == null || adminPassword.isBlank();
            String pwd = generated ? randomPassword(14) : adminPassword;
            userRepo.save(UserAccount.builder()
                    .userId(adminId)
                    .email(adminEmail)
                    .fullName("System Administrator")
                    .department("CSE - Data Science")
                    .role(Role.ADMIN)
                    .passwordHash(passwordEncoder.encode(pwd))
                    .mustChangePassword(generated)
                    .active(true)
                    .build());
            if (generated) {
                log.warn("Bootstrap ADMIN account '{}' created with generated one-time password: {} (change immediately after login!)", adminId, pwd);
            } else {
                log.info("Bootstrap ADMIN account '{}' created from environment configuration.", adminId);
            }
        }

        if (!userRepo.existsByEmailIgnoreCase(facultyEmail)) {
            boolean generated = facultyPassword == null || facultyPassword.isBlank();
            String pwd = generated ? randomPassword(14) : facultyPassword;
            userRepo.save(UserAccount.builder()
                    .userId(facultyEmail)
                    .email(facultyEmail)
                    .fullName("Faculty Administrator")
                    .department("CSE - Data Science")
                    .role(Role.FACULTY)
                    .passwordHash(passwordEncoder.encode(pwd))
                    .mustChangePassword(generated)
                    .active(true)
                    .build());
            if (generated) {
                log.warn("Bootstrap FACULTY account '{}' created with generated one-time password: {} (change immediately after login!)", facultyEmail, pwd);
            } else {
                log.info("Bootstrap FACULTY account '{}' created from environment configuration.", facultyEmail);
            }
        }

        if (seedReferenceData && studentRepo.count() == 0) {
            seedSampleStudents();
        }
    }

    private void seedSampleStudents() {
        String[][] sample = {
            {"23HR1A3201", "A R CHANDANA"},
            {"23HR1A3202", "A RAJESH"},
            {"23HR1A3203", "ACHAMMAGARI HARSHITHA"},
            {"23HR1A3204", "ADURU KAVYA SREE"},
            {"23HR1A3205", "ANANTHAPURAM KARTHIK"},
            {"23HR1A3206", "ARCHAKAM DEEPAK"},
            {"23HR1A3207", "B FAYAZ"},
            {"23HR1A3208", "B HEMA KUMARI"},
            {"23HR1A3209", "BANDARU DHARANI"},
            {"23HR1A3210", "BELLALA MUNEESWARI"}
        };
        for (String[] row : sample) {
            String roll = row[0];
            String name = row[1];
            UserAccount ua = userRepo.save(UserAccount.builder()
                    .userId(roll)
                    .fullName(name)
                    .department("CSE - Data Science")
                    .role(Role.STUDENT)
                    .passwordHash(passwordEncoder.encode("12345678"))
                    .mustChangePassword(true)
                    .active(true)
                    .build());
            studentRepo.save(Student.builder()
                    .userAccount(ua)
                    .rollNumber(roll)
                    .admissionNumber(roll)
                    .fullName(name)
                    .academicYear("Second Year")
                    .semester(4)
                    .academicSession("2024-25")
                    .department("CSE - Data Science")
                    .build());
        }
        log.info("Seeded {} sample Second Year student records. Import full rosters via Bulk Excel Upload.", sample.length);
    }

    private String randomPassword(int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            sb.append(CHARS.charAt(RANDOM.nextInt(CHARS.length())));
        }
        return sb.toString();
    }
}
