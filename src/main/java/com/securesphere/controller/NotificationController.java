package com.securesphere.controller;

import com.securesphere.model.Notification;
import com.securesphere.dto.NotificationDTO;
import com.securesphere.model.AppUser;
import com.securesphere.repository.NotificationRepository;
import com.securesphere.repository.AppUserRepository;
import com.securesphere.exception.AuthenticationException;
import com.securesphere.exception.ResourceNotFoundException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/notifications", "/api/v1/notifications"})
public class NotificationController {

    private final NotificationRepository notificationRepository;
    private final AppUserRepository userRepository;

    public NotificationController(NotificationRepository notificationRepository, AppUserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    @GetMapping
    public List<NotificationDTO> list(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            throw new AuthenticationException("User not authenticated");
        }
        AppUser user = userRepository.findByUsername(userDetails.getUsername()).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return notificationRepository.findTop20ByUserOrderByCreatedAtDesc(user).stream()
                .map(notification -> new NotificationDTO(notification.getId(), notification.getMessage(),
                        notification.isRead(), notification.getCreatedAt()))
                .toList();
    }

    @PostMapping("/{id}/read")
    public Map<String, String> markAsRead(@AuthenticationPrincipal UserDetails userDetails, @PathVariable Long id) {
        if (userDetails == null) {
            throw new AuthenticationException("User not authenticated");
        }
        AppUser user = userRepository.findByUsername(userDetails.getUsername()).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Notification notification = notificationRepository.findByIdAndUser(id, user)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        notification.setRead(true);
        notificationRepository.save(notification);
        return Map.of("message", "Notification marked as read");
    }
}
