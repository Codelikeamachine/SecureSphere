package com.securesphere.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScanResultDTO {
    private Long dependencyId;
    private String ecosystem;
    private String groupId;
    private String artifactId;
    private String version;
    private boolean hasVulnerability;
    private List<ScanVulnerabilityDTO> vulnerabilities;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ScanVulnerabilityDTO {
        private Long dependencyId;
        private Long vulnerabilityId;
        private String cveId;
        private String description;
        private String severity;
        private Double cvssScore;
        private String affectedVersionRange;
        private String safeVersion;
    }
}

