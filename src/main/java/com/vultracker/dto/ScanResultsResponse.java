package com.vultracker.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScanResultsResponse {
    private int totalDependencies;
    private int vulnerableDependencies;
    private List<ScanResultDTO> results;
}

