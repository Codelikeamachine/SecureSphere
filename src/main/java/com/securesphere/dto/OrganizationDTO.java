package com.securesphere.dto;

import com.securesphere.model.MembershipRole;
import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class OrganizationDTO {
    Long id;
    String name;
    MembershipRole role;
}
