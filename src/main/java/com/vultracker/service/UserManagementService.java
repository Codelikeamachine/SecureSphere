package com.vultracker.service;

import com.vultracker.dto.UserManagementDTO;
import com.vultracker.exception.AuthenticationException;
import com.vultracker.exception.ResourceNotFoundException;
import com.vultracker.model.AppUser;
import com.vultracker.model.Role;
import com.vultracker.repository.AppUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class UserManagementService {

    private final AppUserRepository appUserRepository;
    private final ProjectService projectService;
    private final AuditService auditService;

    public UserManagementService(AppUserRepository appUserRepository,
                                 ProjectService projectService,
                                 AuditService auditService) {
        this.appUserRepository = appUserRepository;
        this.projectService = projectService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<UserManagementDTO> getAllUsers(AppUser admin) {
        // Only admins can access user management
        if (admin.getRole() != Role.ADMIN) {
            throw new AuthenticationException("Only admins can access user management");
        }

        return appUserRepository.findAll().stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public UserManagementDTO getUserById(AppUser admin, Long userId) {
        if (admin.getRole() != Role.ADMIN) {
            throw new AuthenticationException("Only admins can access user management");
        }

        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        return toDTO(user);
    }

    @Transactional
    public UserManagementDTO updateUserRole(AppUser admin, Long userId, 
                                           UserManagementDTO.UpdateRoleRequest request) {
        if (admin.getRole() != Role.ADMIN) {
            throw new AuthenticationException("Only admins can update user roles");
        }

        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        try {
            Role newRole = Role.valueOf(request.getRole().toUpperCase());
            Role oldRole = user.getRole();
            user.setRole(newRole);
            appUserRepository.save(user);
            auditService.log(admin, "USER_ROLE_UPDATE", "Updated role for " + user.getUsername() + " from " + oldRole + " to " + newRole);
            auditService.notify(user, "Role updated", "Your role is now " + newRole.name());
            return toDTO(user);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid role: " + request.getRole());
        }
    }

    @Transactional
    public void assignProjectToUser(AppUser admin, Long userId, 
                                   UserManagementDTO.AssignProjectRequest request) {
        if (admin.getRole() != Role.ADMIN) {
            throw new AuthenticationException("Only admins can assign projects");
        }

        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        projectService.assignUserToProject(admin, user, request.getProjectId());
        auditService.log(admin, "USER_PROJECT_ASSIGN", "Assigned project " + request.getProjectId() + " to " + user.getUsername());
        auditService.notify(user, "Project assigned", "You were assigned to project ID " + request.getProjectId());
    }

    @Transactional
    public void deleteUser(AppUser admin, Long userId) {
        if (admin.getRole() != Role.ADMIN) {
            throw new AuthenticationException("Only admins can delete users");
        }

        if (admin.getId().equals(userId)) {
            throw new IllegalArgumentException("Cannot delete yourself");
        }

        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        auditService.log(admin, "USER_DELETE", "Deleted user " + user.getUsername());
        appUserRepository.delete(user);
    }

    private UserManagementDTO toDTO(AppUser user) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        return UserManagementDTO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .role(user.getRole().name())
                .status("ACTIVE")
                .createdAt(user.getCreatedAt() != null ? user.getCreatedAt().format(formatter) : "")
                .build();
    }
}

