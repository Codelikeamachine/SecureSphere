package com.vultracker.controller;

import com.vultracker.dto.OrganizationDTO;
import com.vultracker.dto.OrganizationMemberDTO;
import com.vultracker.exception.AuthenticationException;
import com.vultracker.exception.ResourceNotFoundException;
import com.vultracker.model.MembershipRole;
import com.vultracker.model.OrganizationMembership;
import com.vultracker.repository.AppUserRepository;
import com.vultracker.repository.OrganizationMembershipRepository;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/organizations")
public class OrganizationController {

    private final AppUserRepository userRepository;
    private final OrganizationMembershipRepository membershipRepository;

    public OrganizationController(
            AppUserRepository userRepository,
            OrganizationMembershipRepository membershipRepository
    ) {
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
    }

    @GetMapping
    public List<OrganizationDTO> listMemberships(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            throw new AuthenticationException("User not authenticated");
        }
        Long userId = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"))
                .getId();
        return membershipRepository.findAllByUserIdOrderByCreatedAtAsc(userId).stream()
                .map(this::toDto)
                .toList();
    }

    @GetMapping("/{organizationId}/members")
    public List<OrganizationMemberDTO> listMembers(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long organizationId
    ) {
        OrganizationMembership requester = requireMembership(userDetails, organizationId);
        if (requester.getRole() != MembershipRole.OWNER
                && requester.getRole() != MembershipRole.ADMIN
                && requester.getRole() != MembershipRole.SECURITY_ADMIN
                && requester.getRole() != MembershipRole.SECURITY) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Only organization administrators can view members");
        }
        return membershipRepository.findAllByOrganizationIdOrderByCreatedAtAsc(organizationId).stream()
                .map(this::toMemberDto)
                .toList();
    }

    private OrganizationMembership requireMembership(UserDetails userDetails, Long organizationId) {
        if (userDetails == null) {
            throw new AuthenticationException("User not authenticated");
        }
        Long userId = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"))
                .getId();
        return membershipRepository.findByUserIdAndOrganizationId(userId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
    }

    private OrganizationDTO toDto(OrganizationMembership membership) {
        return OrganizationDTO.builder()
                .id(membership.getOrganization().getId())
                .name(membership.getOrganization().getName())
                .role(membership.getRole())
                .build();
    }

    private OrganizationMemberDTO toMemberDto(OrganizationMembership membership) {
        return OrganizationMemberDTO.builder()
                .userId(membership.getUser().getId())
                .username(membership.getUser().getUsername())
                .email(membership.getUser().getEmail())
                .role(membership.getRole())
                .build();
    }
}
