package com.vultracker.controller;

import com.vultracker.dto.DashboardSummaryDTO;
import com.vultracker.model.AppUser;
import com.vultracker.repository.AppUserRepository;
import com.vultracker.service.VulnerabilityTrackingService;
import com.vultracker.exception.AuthenticationException;
import com.vultracker.exception.ResourceNotFoundException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/dashboard", "/api/v1/dashboard"})
@CrossOrigin(origins = "http://localhost:5173")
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
