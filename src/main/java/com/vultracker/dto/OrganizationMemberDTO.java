package com.vultracker.dto;

import com.vultracker.model.MembershipRole;
import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class OrganizationMemberDTO {
    Long userId;
    String username;
    String email;
    MembershipRole role;
}
