package com.vultracker.dto;

import com.vultracker.model.MembershipRole;
import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class OrganizationDTO {
    Long id;
    String name;
    MembershipRole role;
}
