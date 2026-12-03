package com.comicbook.repository;

import com.comicbook.model.AdminAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AdminAuditLogRepository extends JpaRepository<AdminAuditLog, String> {
    List<AdminAuditLog> findTop50ByOrderByCreatedAtDesc();
}
