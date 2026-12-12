package com.vultracker.dto;

import com.vultracker.model.FindingStatus;
import jakarta.validation.constraints.NotNull;

public record FindingStatusRequest(@NotNull FindingStatus status) {}
