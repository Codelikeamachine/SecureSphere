package com.securesphere.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ProjectMemberRequest(@NotNull @Positive Long userId) {}
