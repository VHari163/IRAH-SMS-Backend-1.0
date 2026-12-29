package com.studentsmanagement.students_management.service;

import com.studentsmanagement.students_management.entity.AuditLog;
import com.studentsmanagement.students_management.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public void log(String actorUserId, String actorRole, String action,
                    String targetType, String targetId, String details, String ipAddress) {
        String safeDetails = details == null ? null :
                (details.length() > 490 ? details.substring(0, 490) : details);
        auditLogRepository.save(AuditLog.builder()
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .details(safeDetails)
                .ipAddress(ipAddress)
                .build());
    }
}
