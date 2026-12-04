package com.eventhive.eventhive.repository;

import com.eventhive.eventhive.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findTop100ByOrderByCreatedAtDescIdDesc();

    List<AuditLog> findTop100ByActorRoleIgnoreCaseOrderByCreatedAtDescIdDesc(String actorRole);

    long countByActorId(Long actorId);
}
