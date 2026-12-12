package com.vultracker.controller;

import com.vultracker.dto.DependencyInputDTO;
import com.vultracker.dto.ManualScanRequest;
import com.vultracker.dto.ScanResultDTO;
import com.vultracker.dto.ScanResultsResponse;
import com.vultracker.model.AppUser;
import com.vultracker.repository.AppUserRepository;
import com.vultracker.service.PomScannerService;
import com.vultracker.service.ProjectService;
import com.vultracker.service.VulnerabilityTrackingService;
import com.vultracker.exception.AuthenticationException;
import com.vultracker.exception.ResourceNotFoundException;
import jakarta.validation.Valid;
import org.dom4j.DocumentException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping({"/api/scan", "/api/v1/scan"})
@CrossOrigin(origins = "http://localhost:5173")
public class ScanController {

    private final PomScannerService pomScannerService;
    private final VulnerabilityTrackingService trackingService;
    private final AppUserRepository userRepository;
    private final ProjectService projectService;

    public ScanController(
            PomScannerService pomScannerService,
            VulnerabilityTrackingService trackingService,
            AppUserRepository userRepository,
            ProjectService projectService
    ) {
        this.pomScannerService = pomScannerService;
        this.trackingService = trackingService;
        this.userRepository = userRepository;
        this.projectService = projectService;
    }

    @PostMapping("/upload-pom")
    public ScanResultsResponse scanPom(@AuthenticationPrincipal UserDetails userDetails,
                                       @RequestParam("file") MultipartFile file,
                                       @RequestParam("projectId") Long projectId)
            throws IOException, DocumentException {
        if (userDetails == null) {
            throw new AuthenticationException("User not authenticated");
        }
        AppUser user = userRepository.findByUsername(userDetails.getUsername()).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        projectService.getProjectOrThrow(user, projectId);
        List<DependencyInputDTO> dependencies = pomScannerService.extractDependencies(file.getInputStream());
        return buildResponse(user, projectId, dependencies);
    }

    @PostMapping("/manual")
    public ScanResultsResponse scanManual(@AuthenticationPrincipal UserDetails userDetails,
                                          @Valid @RequestBody ManualScanRequest request) {
        if (userDetails == null) {
            throw new AuthenticationException("User not authenticated");
        }
        AppUser user = userRepository.findByUsername(userDetails.getUsername()).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        projectService.getProjectOrThrow(user, request.getProjectId());
        return buildResponse(user, request.getProjectId(), request.getDependencies());
    }

    private ScanResultsResponse buildResponse(AppUser user, Long projectId, List<DependencyInputDTO> dependencies) {
        List<ScanResultDTO> results = pomScannerService.scanDependencies(dependencies);
        int vulnerableCount = (int) results.stream().filter(ScanResultDTO::isHasVulnerability).count();
        trackingService.recordScan(user, projectId, results.size(), vulnerableCount);

        return ScanResultsResponse.builder()
                .totalDependencies(results.size())
                .vulnerableDependencies(vulnerableCount)
                .results(results)
                .build();
    }
}
