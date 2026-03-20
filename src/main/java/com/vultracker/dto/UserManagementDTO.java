package com.vultracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserManagementDTO {
    private Long id;
    private String username;
    private String email;
    private String role;
    private String status;
    private String createdAt;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UpdateRoleRequest {
        @NotNull(message = "User ID is required")
        private Long userId;
        
        @NotBlank(message = "Role is required")
        private String role; // ADMIN, SECURITY, DEVELOPER, VIEWER
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AssignProjectRequest {
        @NotNull(message = "User ID is required")
        private Long userId;
        
        @NotNull(message = "Project ID is required")
        private Long projectId;
    }
}

