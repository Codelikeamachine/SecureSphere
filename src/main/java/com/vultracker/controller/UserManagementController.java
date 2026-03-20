package com.vultracker.controller;

import com.vultracker.dto.UserManagementDTO;
import com.vultracker.model.AppUser;
import com.vultracker.model.Role;
import com.vultracker.service.UserManagementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/admin/users", "/api/v1/admin/users"})
@CrossOrigin(origins = "http://localhost:5173")
public class UserManagementController {

    private final UserManagementService userManagementService;

    public UserManagementController(UserManagementService userManagementService) {
        this.userManagementService = userManagementService;
    }

    @GetMapping
    public ResponseEntity<List<UserManagementDTO>> getAllUsers(
            @AuthenticationPrincipal AppUser admin) {
        return ResponseEntity.ok(userManagementService.getAllUsers(admin));
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserManagementDTO> getUserById(
            @AuthenticationPrincipal AppUser admin,
            @PathVariable Long id) {
        return ResponseEntity.ok(userManagementService.getUserById(admin, id));
    }

    @PutMapping("/{id}/role")
    public ResponseEntity<UserManagementDTO> updateUserRole(
            @AuthenticationPrincipal AppUser admin,
            @PathVariable Long id,
            @Valid @RequestBody UserManagementDTO.UpdateRoleRequest request) {
        return ResponseEntity.ok(userManagementService.updateUserRole(admin, id, request));
    }


    @PutMapping("/{id}/project")
    public ResponseEntity<Map<String, String>> assignProject(
            @AuthenticationPrincipal AppUser admin,
            @PathVariable Long id,
            @Valid @RequestBody UserManagementDTO.AssignProjectRequest request) {
        userManagementService.assignProjectToUser(admin, id, request);
        return ResponseEntity.ok(Map.of("message", "Project assigned successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteUser(
            @AuthenticationPrincipal AppUser admin,
            @PathVariable Long id) {
        userManagementService.deleteUser(admin, id);
        return ResponseEntity.ok(Map.of("message", "User deleted successfully"));
    }

    @GetMapping("/roles/available")
    public ResponseEntity<Map<String, Object>> getAvailableRoles() {
        Map<String, Object> roles = Map.of(
                "roles", List.of(
                        Map.of(
                                "value", "ADMIN",
                                "label", "Admin",
                                "description", "Full access"
                        ),
                        Map.of(
                                "value", "SECURITY",
                                "label", "Security",
                                "description", "Can upload POM and log vulnerabilities"
                        ),
                        Map.of(
                                "value", "DEVELOPER",
                                "label", "Developer",
                                "description", "Can view and update vulnerability status"
                        ),
                        Map.of(
                                "value", "VIEWER",
                                "label", "Viewer",
                                "description", "Read-only access"
                        )
                )
        );
        return ResponseEntity.ok(roles);
    }
}

