package com.securesphere.controller;

import com.securesphere.dto.DashboardSummaryDTO;
import com.securesphere.model.AppUser;
import com.securesphere.repository.AppUserRepository;
import com.securesphere.service.VulnerabilityTrackingService;
import com.securesphere.exception.AuthenticationException;
import com.securesphere.exception.ResourceNotFoundException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/dashboard", "/api/v1/dashboard"})
public class DashboardController {

    private final VulnerabilityTrackingService trackingService;
    private final AppUserRepository userRepository;

    public DashboardController(VulnerabilityTrackingService trackingService, AppUserRepository userRepository) {
        this.trackingService = trackingService;
        this.userRepository = userRepository;
    }

    @GetMapping("/summary")
    public DashboardSummaryDTO getSummary(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            throw new AuthenticationException("User not authenticated");
        }
        AppUser user = userRepository.findByUsername(userDetails.getUsername()).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return trackingService.getDashboardSummary(user);
    }
}
