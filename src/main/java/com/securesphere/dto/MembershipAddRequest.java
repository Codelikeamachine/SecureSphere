package com.securesphere.dto;

import com.securesphere.model.MembershipRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record MembershipAddRequest(@NotBlank @Email String email, @NotNull MembershipRole role) {}
