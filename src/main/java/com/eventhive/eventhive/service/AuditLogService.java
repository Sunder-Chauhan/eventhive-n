package com.eventhive.eventhive.service;

import com.eventhive.eventhive.entity.AuditLog;
import com.eventhive.eventhive.repository.AuditLogRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public AuditLog log(Long actorId,
                        String actorName,
                        String actorEmail,
                        String actorRole,
                        String action,
                        String targetType,
                        Long targetId,
                        String targetName,
                        String details) {
        AuditLog entry = new AuditLog();
        entry.setActorId(actorId);
        entry.setActorName((actorName == null || actorName.isBlank()) ? "System" : actorName.trim());
        entry.setActorEmail(actorEmail);
        entry.setActorRole((actorRole == null || actorRole.isBlank()) ? "SYSTEM" : actorRole.trim().toUpperCase());
        entry.setAction(action);
        entry.setTargetType(targetType);
        entry.setTargetId(targetId);
        entry.setTargetName(targetName);
        entry.setDetails(details);
        entry.setCreatedAt(LocalDateTime.now());
        return auditLogRepository.save(entry);
    }

    public List<AuditLog> getLogs(String roleFilter) {
        if (roleFilter != null && !roleFilter.isBlank() && !"ALL".equalsIgnoreCase(roleFilter.trim())) {
            return auditLogRepository.findTop100ByActorRoleIgnoreCaseOrderByCreatedAtDescIdDesc(roleFilter.trim());
        }
        return auditLogRepository.findTop100ByOrderByCreatedAtDescIdDesc();
    }
}
