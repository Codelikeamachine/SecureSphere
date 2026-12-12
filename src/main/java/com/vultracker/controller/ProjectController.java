package com.vultracker.controller;

import com.vultracker.dto.ProjectDTO;
import com.vultracker.dto.ProjectRequest;
import com.vultracker.model.AppUser;
import com.vultracker.repository.AppUserRepository;
import com.vultracker.service.ProjectService;
import com.vultracker.exception.AuthenticationException;
import com.vultracker.exception.ResourceNotFoundException;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/projects", "/api/v1/projects", "/api/products", "/api/v1/products"})
@CrossOrigin(origins = "http://localhost:5173")
public class ProjectController {

    private final ProjectService projectService;
    private final AppUserRepository userRepository;

    public ProjectController(ProjectService projectService, AppUserRepository userRepository) {
        this.projectService = projectService;
        this.userRepository = userRepository;
    }

    @GetMapping
    public List<ProjectDTO> list(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(required = false) Long organizationId
    ) {
        if (userDetails == null) {
            throw new AuthenticationException("User not authenticated");
        }
        AppUser user = userRepository.findByUsername(userDetails.getUsername()).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return projectService.listProjects(user, organizationId);
    }

    @PostMapping
    public ProjectDTO create(@AuthenticationPrincipal UserDetails userDetails, @Valid @RequestBody ProjectRequest request) {
        if (userDetails == null) {
            throw new AuthenticationException("User not authenticated");
        }
        AppUser user = userRepository.findByUsername(userDetails.getUsername()).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return projectService.createProject(user, request);
    }
}
