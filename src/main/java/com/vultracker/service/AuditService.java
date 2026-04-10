package com.vultracker.service;

import com.vultracker.model.AppUser;
import com.vultracker.model.AuditLog;
import com.vultracker.model.Notification;
import com.vultracker.repository.AuditLogRepository;
import com.vultracker.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final NotificationRepository notificationRepository;

    public AuditService(AuditLogRepository auditLogRepository,
                        NotificationRepository notificationRepository) {
        this.auditLogRepository = auditLogRepository;
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public void log(AppUser user, String action, String details) {
        auditLogRepository.save(AuditLog.builder()
                .user(user)
                .action(action)
                .details(details)
                .build());
    }

    @Transactional
    public void notify(AppUser user, String message) {
        notificationRepository.save(Notification.builder()
                .user(user)
                .message(message)
                .isRead(false)
                .build());
    }
}
