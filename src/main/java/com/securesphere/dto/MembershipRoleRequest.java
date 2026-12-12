package com.securesphere.dto;

import com.securesphere.model.MembershipRole;
import jakarta.validation.constraints.NotNull;

public record MembershipRoleRequest(@NotNull MembershipRole role) {}
