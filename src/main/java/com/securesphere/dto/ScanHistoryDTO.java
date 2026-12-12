package com.securesphere.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScanHistoryDTO {
    private Long id;
    private Long projectId;
    private String projectName;
    private Integer totalDependencies;
    private Integer vulnerableCount;
    private LocalDateTime scannedAt;
    private String status;
    private String errorMessage;
    private LocalDateTime finishedAt;
}

