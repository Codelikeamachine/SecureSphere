package com.securesphere.dto;

import java.time.LocalDateTime;

public record NotificationDTO(Long id, String message, boolean isRead, LocalDateTime createdAt) {}
