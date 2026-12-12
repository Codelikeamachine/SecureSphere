package com.securesphere.dto;

import com.securesphere.model.FindingStatus;
import jakarta.validation.constraints.NotNull;

public record FindingStatusRequest(@NotNull FindingStatus status) {}
