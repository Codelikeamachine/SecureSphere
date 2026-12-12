package com.vultracker.dto;

import java.time.LocalDateTime;

public record NotificationDTO(Long id, String message, boolean isRead, LocalDateTime createdAt) {}
