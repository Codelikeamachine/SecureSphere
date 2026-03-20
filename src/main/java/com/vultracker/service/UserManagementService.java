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

    public UserManagementService(AppUserRepository appUserRepository, ProjectService projectService) {
        this.appUserRepository = appUserRepository;
        this.projectService = projectService;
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
            user.setRole(newRole);
            appUserRepository.save(user);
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

