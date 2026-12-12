package com.securesphere.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DependencyDTO {
    private Long id;
    private String groupId;
    private String artifactId;
    private String version;

    public String getFullName() {
        return groupId + ":" + artifactId + ":" + version;
    }
}

