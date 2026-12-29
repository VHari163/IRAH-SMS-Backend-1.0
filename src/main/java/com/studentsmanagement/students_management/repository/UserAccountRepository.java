package com.studentsmanagement.students_management.repository;

import com.studentsmanagement.students_management.entity.Role;
import com.studentsmanagement.students_management.entity.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByUserIdIgnoreCase(String userId);
    Optional<UserAccount> findByEmailIgnoreCase(String email);
    Optional<UserAccount> findByUserIdIgnoreCaseOrEmailIgnoreCase(String userId, String email);
    List<UserAccount> findByRoleOrderByFullNameAsc(Role role);
    boolean existsByUserIdIgnoreCase(String userId);
    boolean existsByEmailIgnoreCase(String email);
}
