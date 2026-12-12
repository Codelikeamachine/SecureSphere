package com.securesphere.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record FindingAssignmentRequest(@NotNull @Positive Long userId) {}
