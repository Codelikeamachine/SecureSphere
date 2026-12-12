package com.securesphere.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrackVulnerabilitiesRequest {
    private Long projectId;
    private String notes;

    @Valid
    @NotEmpty(message = "At least one selection is required")
    private List<TrackedSelectionDTO> selections;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TrackedSelectionDTO {
        @NotNull(message = "dependencyId is required")
        private Long dependencyId;

        @NotNull(message = "vulnerabilityId is required")
        private Long vulnerabilityId;
    }
}

