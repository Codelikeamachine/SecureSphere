package com.securesphere.controller;

import com.securesphere.dto.ProjectDTO;
import com.securesphere.dto.ProjectRequest;
import com.securesphere.model.AppUser;
import com.securesphere.repository.AppUserRepository;
import com.securesphere.service.ProjectService;
import com.securesphere.exception.AuthenticationException;
import com.securesphere.exception.ResourceNotFoundException;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/projects", "/api/v1/projects", "/api/products", "/api/v1/products"})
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
