package com.vultracker.service;

import com.vultracker.dto.ProjectDTO;
import com.vultracker.dto.ProjectRequest;
import com.vultracker.exception.AuthenticationException;
import com.vultracker.exception.ConflictException;
import com.vultracker.exception.ResourceNotFoundException;
import com.vultracker.model.AppUser;
import com.vultracker.model.Project;
import com.vultracker.model.Role;
import com.vultracker.repository.ProjectRepository;
import com.vultracker.repository.AppUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final AppUserRepository appUserRepository;

    public ProjectService(ProjectRepository projectRepository, AppUserRepository appUserRepository) {
        this.projectRepository = projectRepository;
        this.appUserRepository = appUserRepository;
    }

    @Transactional(readOnly = true)
    public List<ProjectDTO> listProjects(AppUser user) {
        AppUser managedUser = requireManagedUser(user);
        List<Project> projects;
        if (managedUser.getRoles().stream().anyMatch(role -> role.getName().equals(Role.ADMIN))) {
            projects = projectRepository.findAllByOrderByCreatedAtDesc();
        } else {
            projects = managedUser.getProjects().stream().toList();
        }
        return projects.stream().map(this::toDto).toList();
    }

    @Transactional
    public ProjectDTO createProject(AppUser user, ProjectRequest request) {
        AppUser managedUser = requireManagedUser(user);
        String normalizedName = request.getName().trim();
        if (projectRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new ConflictException("Project name already exists");
        }

        Project project = projectRepository.save(Project.builder()
                .name(normalizedName)
                .description(normalize(request.getDescription()))
                .build());

        // Add the creator to the project
        managedUser.getProjects().add(project);
        appUserRepository.save(managedUser);

        return toDto(project);
    }

    @Transactional(readOnly = true)
    public Project getProjectOrThrow(AppUser user, Long projectId) {
        AppUser managedUser = requireManagedUser(user);
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        if (managedUser.getRoles().stream().anyMatch(role -> role.getName() == Role.ADMIN) ||
            managedUser.getProjects().contains(project)) {
            return project;
        }
        throw new ResourceNotFoundException("Project not found");
    }

    @Transactional
    public void assignUserToProject(AppUser actor, AppUser targetUser, Long projectId) {
        AppUser managedActor = requireManagedUser(actor);
        AppUser managedTargetUser = requireManagedUser(targetUser);

        if (!managedActor.getRoles().stream().anyMatch(role -> role.getName().equals(Role.ADMIN))) {
            throw new AuthenticationException("Only admins can assign projects");
        }
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));

        if (!managedTargetUser.getProjects().contains(project)) {
            managedTargetUser.getProjects().add(project);
            appUserRepository.save(managedTargetUser);
        }
    }

    private AppUser requireManagedUser(AppUser user) {
        return appUserRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private ProjectDTO toDto(Project project) {
        return ProjectDTO.builder()
                .id(project.getId())
                .name(project.getName())
                .description(project.getDescription())
                .createdAt(project.getCreatedAt())
                .build();
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
