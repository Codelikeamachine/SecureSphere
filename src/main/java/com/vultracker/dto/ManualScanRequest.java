package com.vultracker.dto;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ManualScanRequest {
    private Long projectId;

    @Valid
    private List<DependencyInputDTO> dependencies;
}

