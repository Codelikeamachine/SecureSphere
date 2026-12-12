package com.securesphere.dto;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ManualScanRequest {
    @NotNull @Positive
    private Long projectId;

    @Valid
    @NotEmpty
    @Size(max = 5000)
    private List<DependencyInputDTO> dependencies;
}

