package com.vultracker.dto;

import com.vultracker.model.MembershipRole;
import jakarta.validation.constraints.NotNull;

public record MembershipRoleRequest(@NotNull MembershipRole role) {}
