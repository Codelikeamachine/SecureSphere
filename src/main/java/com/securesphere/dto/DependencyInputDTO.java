package com.securesphere.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
    @Size(max = 255)
    private String groupId;

    @NotBlank(message = "artifactId is required")
    @Size(max = 255)
    private String artifactId;

    @NotBlank(message = "version is required")
    @Size(max = 100)
    private String version;
}

