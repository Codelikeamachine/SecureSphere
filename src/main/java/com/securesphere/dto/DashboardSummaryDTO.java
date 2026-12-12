package com.securesphere.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DashboardSummaryDTO {
    private long openCount;
    private long fixedCount;
    private long nonFixableCount;
    private long totalTracked;
    private double projectRiskScore;
    private Map<String, Long> severityBreakdown;
    private List<UserVulnerabilityDTO> recentVulnerabilities;
    private List<ScanHistoryDTO> recentScans;
}

