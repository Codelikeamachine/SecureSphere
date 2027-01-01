package com.securesphere.controller;

import com.securesphere.dto.OrganizationDTO;
import com.securesphere.dto.OrganizationMemberDTO;
import com.securesphere.dto.MembershipRoleRequest;
import com.securesphere.dto.MembershipAddRequest;
import com.securesphere.exception.AuthenticationException;
import com.securesphere.exception.ResourceNotFoundException;
import com.securesphere.model.MembershipRole;
import com.securesphere.model.OrganizationMembership;
import com.securesphere.repository.AppUserRepository;
import com.securesphere.repository.OrganizationMembershipRepository;
import com.securesphere.repository.OrganizationRepository;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import jakarta.validation.Valid;
import com.securesphere.service.AuditService;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@RestController
@RequestMapping("/api/v1/organizations")
public class OrganizationController {

    private final AppUserRepository userRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final OrganizationRepository organizationRepository;
    private final AuditService auditService;

    public OrganizationController(
            AppUserRepository userRepository,
            OrganizationMembershipRepository membershipRepository,
            OrganizationRepository organizationRepository,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
        this.organizationRepository = organizationRepository;
        this.auditService = auditService;
    }

    @PatchMapping("/{organizationId}/members/{memberId}/role")
    @Transactional
    public OrganizationMemberDTO updateMemberRole(@AuthenticationPrincipal UserDetails userDetails,
                                                   @PathVariable Long organizationId,
                                                   @PathVariable Long memberId,
                                                   @Valid @RequestBody MembershipRoleRequest request) {
        organizationRepository.lockById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
        OrganizationMembership actor = requireMembership(userDetails, organizationId);
        if (actor.getRole() != MembershipRole.OWNER && actor.getRole() != MembershipRole.ADMIN)
            throw new org.springframework.security.access.AccessDeniedException("Only organization owners or admins can change member roles");
        OrganizationMembership target = membershipRepository.findByUserIdAndOrganizationId(memberId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization member not found"));
        if (target.getRole() == MembershipRole.OWNER && actor.getRole() != MembershipRole.OWNER)
            throw new org.springframework.security.access.AccessDeniedException("Only an owner can change an owner role");
        if ((request.role() == MembershipRole.OWNER || request.role() == MembershipRole.ADMIN || request.role() == MembershipRole.SECURITY_ADMIN)
                && actor.getRole() != MembershipRole.OWNER)
            throw new org.springframework.security.access.AccessDeniedException("Only an owner can grant elevated organization roles");
        MembershipRole previous = target.getRole();
        if (previous == MembershipRole.OWNER && request.role() != MembershipRole.OWNER
                && membershipRepository.countByOrganizationIdAndRole(organizationId, MembershipRole.OWNER) <= 1)
            throw new IllegalArgumentException("An organization must keep at least one owner");
        target.setRole(request.role());
        auditService.log(actor.getUser(), "ORGANIZATION_MEMBER_ROLE_CHANGED",
                "organization=" + organizationId + ", member=" + memberId + ", from=" + previous + ", to=" + request.role());
        return toMemberDto(membershipRepository.save(target));
    }

    @PostMapping("/{organizationId}/members")
    @Transactional
    public OrganizationMemberDTO addMember(@AuthenticationPrincipal UserDetails userDetails,
                                           @PathVariable Long organizationId,
                                           @Valid @RequestBody MembershipAddRequest request) {
        OrganizationMembership actor = requireMembership(userDetails, organizationId);
        if (actor.getRole() != MembershipRole.OWNER && actor.getRole() != MembershipRole.ADMIN)
            throw new org.springframework.security.access.AccessDeniedException("Only organization owners or admins can add members");
        if (actor.getRole() != MembershipRole.OWNER
                && request.role() != MembershipRole.DEVELOPER
                && request.role() != MembershipRole.SECURITY
                && request.role() != MembershipRole.VIEWER)
            throw new org.springframework.security.access.AccessDeniedException("Admins can add developers, security members, or viewers");
        var user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new ResourceNotFoundException("No registered account exists for this email"));
        if (membershipRepository.existsByUserIdAndOrganizationId(user.getId(), organizationId))
            throw new com.securesphere.exception.ConflictException("This user is already a member of the organization");
        OrganizationMembership membership = membershipRepository.save(OrganizationMembership.builder()
                .organization(actor.getOrganization())
                .user(user)
                .role(request.role())
                .build());
        auditService.log(actor.getUser(), "ORGANIZATION_MEMBER_ADDED",
                "organization=" + organizationId + ", member=" + user.getId() + ", role=" + request.role());
        return toMemberDto(membership);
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
