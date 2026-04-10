package com.vultracker.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DependencyInputDTO {
    @NotBlank(message = "groupId is required")
    private String groupId;

    @NotBlank(message = "artifactId is required")
    private String artifactId;

    @NotBlank(message = "version is required")
    private String version;
}

