package com.securesphere.controller;

import com.securesphere.dto.DependencyInputDTO;
import com.securesphere.dto.ManualScanRequest;
import com.securesphere.dto.ScanResultsResponse;
import com.securesphere.model.AppUser;
import com.securesphere.repository.AppUserRepository;
import com.securesphere.service.ProjectService;
import com.securesphere.service.VulnerabilityTrackingService;
import com.securesphere.service.ManifestParserService;
import com.securesphere.service.ScanExecutionService;
import com.securesphere.model.ScanHistory;
import com.securesphere.repository.ScanHistoryRepository;
import com.securesphere.exception.AuthenticationException;
import com.securesphere.exception.ResourceNotFoundException;
import jakarta.validation.Valid;
import org.dom4j.DocumentException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.ResponseEntity;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping({"/api/scan", "/api/v1/scan"})
public class ScanController {

    private final VulnerabilityTrackingService trackingService;
    private final AppUserRepository userRepository;
    private final ProjectService projectService;
    private final ManifestParserService manifestParserService;
    private final ScanExecutionService scanExecutionService;
    private final ScanHistoryRepository scanHistoryRepository;

    public ScanController(
            VulnerabilityTrackingService trackingService,
            AppUserRepository userRepository,
            ProjectService projectService,
            ManifestParserService manifestParserService,
            ScanExecutionService scanExecutionService,
            ScanHistoryRepository scanHistoryRepository
    ) {
        this.trackingService = trackingService;
        this.userRepository = userRepository;
        this.projectService = projectService;
        this.manifestParserService = manifestParserService;
        this.scanExecutionService = scanExecutionService;
        this.scanHistoryRepository = scanHistoryRepository;
    }

    @PostMapping("/upload-pom")
    public ResponseEntity<ScanResultsResponse> scanPom(@AuthenticationPrincipal UserDetails userDetails,
                                       @RequestParam("file") MultipartFile file,
                                       @RequestParam("projectId") Long projectId)
            throws IOException, DocumentException {
        if (userDetails == null) {
            throw new AuthenticationException("User not authenticated");
        }
        AppUser user = userRepository.findByUsername(userDetails.getUsername()).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        projectService.getProjectOrThrow(user, projectId);
        if (file.isEmpty() || file.getSize() > 10L * 1024 * 1024) {
            throw new IllegalArgumentException("Manifest must be non-empty and no larger than 10 MB");
        }
        List<DependencyInputDTO> dependencies = manifestParserService.parse(file.getOriginalFilename(), file.getInputStream());
        return queueResponse(user, projectId, dependencies);
    }

    @PostMapping("/manual")
    public ResponseEntity<ScanResultsResponse> scanManual(@AuthenticationPrincipal UserDetails userDetails,
                                          @Valid @RequestBody ManualScanRequest request) {
        if (userDetails == null) {
            throw new AuthenticationException("User not authenticated");
        }
        AppUser user = userRepository.findByUsername(userDetails.getUsername()).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        projectService.getProjectOrThrow(user, request.getProjectId());
        List<DependencyInputDTO> inventory = projectService.mergeManualInventory(
                user, request.getProjectId(), request.getDependencies());
        return queueResponse(user, request.getProjectId(), inventory);
    }

    @GetMapping("/{scanId}")
    public ScanResultsResponse getScan(@AuthenticationPrincipal UserDetails userDetails, @PathVariable Long scanId) {
        if (userDetails == null) throw new AuthenticationException("User not authenticated");
        AppUser user = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        ScanHistory scan = scanHistoryRepository.findById(scanId)
                .orElseThrow(() -> new ResourceNotFoundException("Scan not found"));
        projectService.getProjectOrThrow(user, scan.getProjectId());
        return trackingService.getScan(scanId);
    }

    private ResponseEntity<ScanResultsResponse> queueResponse(AppUser user, Long projectId, List<DependencyInputDTO> dependencies) {
        if (dependencies == null || dependencies.isEmpty()) throw new IllegalArgumentException("The manifest contains no supported, versioned dependencies");
        if (dependencies.size() > 5000) throw new IllegalArgumentException("A scan may contain at most 5000 dependencies");
        ScanHistory scan = trackingService.queueScan(user, projectId);
        try {
            scanExecutionService.execute(scan.getId(), projectId, List.copyOf(dependencies));
        } catch (org.springframework.core.task.TaskRejectedException e) {
            trackingService.failScan(scan.getId(), "Scan queue is full. Please retry shortly.");
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, "Scan queue is full. Please retry shortly.");
        }
        return ResponseEntity.accepted().body(ScanResultsResponse.builder().scanId(scan.getId())
                .status(scan.getStatus()).totalDependencies(0).vulnerableDependencies(0).results(List.of()).build());
    }
}
