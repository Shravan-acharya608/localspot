package com.foodspot.common;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuditService {

    private final AuditLogRepository repository;

    public AuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    public void record(String actorUid, String actorRole, String action, String targetType, String targetId, String details) {
        String safeUid = (actorUid == null || actorUid.isBlank()) ? "ANONYMOUS" : actorUid;
        String safeRole = (actorRole == null || actorRole.isBlank()) ? "GUEST" : actorRole;
        String safeDetails = details != null && details.length() > 480 ? details.substring(0, 480) : details;
        repository.save(new AuditLog(safeUid, safeRole, action, targetType, targetId, safeDetails));
    }

    public List<AuditLog> recentLogs() {
        return repository.findTop100ByOrderByCreatedAtDesc();
    }
}
