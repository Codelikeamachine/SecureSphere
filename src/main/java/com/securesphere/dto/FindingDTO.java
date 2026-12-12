package com.securesphere.dto;

import com.securesphere.model.FindingStatus;
import java.time.LocalDateTime;

public record FindingDTO(Long id, Long organizationId, Long productId, String productName,
                         Long dependencyId, String ecosystem, String packageName, String installedVersion,
                         String cveId, String title, String description, String severity, Double cvssScore,
                         String cvssVector, String affectedRange, String fixedVersion, FindingStatus status,
                         String cweId, String referencesJson, Long assignedUserId, String assignedUsername, LocalDateTime firstDetectedAt,
                         LocalDateTime lastDetectedAt, LocalDateTime remediationDeadline, boolean detected) {}
