package com.securesphere.service;

import com.securesphere.dto.FindingDTO;
import com.securesphere.exception.ResourceNotFoundException;
import com.securesphere.model.*;
import com.securesphere.repository.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class FindingService {
    private final VulnerabilityFindingRepository findings;
    private final OrganizationMembershipRepository memberships;
    private final AppUserRepository users;
    private final ProjectService projectService;
    private final AuditService audit;

    public FindingService(VulnerabilityFindingRepository findings, OrganizationMembershipRepository memberships,
                          AppUserRepository users, ProjectService projectService, AuditService audit) {
        this.findings = findings; this.memberships = memberships; this.users = users;
        this.projectService = projectService; this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<FindingDTO> list(AppUser user, Long organizationId) {
        OrganizationMembership membership = requireMembership(user.getId(), organizationId);
        List<Long> visibleProjects = projectService.listProjects(user, organizationId).stream().map(p -> p.getId()).toList();
        return findings.findAllByProjectOrganizationIdOrderByLastDetectedAtDesc(organizationId).stream()
                .filter(f -> visibleProjects.contains(f.getProject().getId()))
                .filter(f -> !isDeveloper(membership.getRole()) || (f.getAssignedUser() != null && f.getAssignedUser().getId().equals(user.getId())))
                .map(this::toDto).toList();
    }

    @Transactional
    public FindingDTO changeStatus(AppUser actor, Long organizationId, Long findingId, FindingStatus status) {
        VulnerabilityFinding finding = requireFinding(organizationId, findingId);
        OrganizationMembership membership = requireMembership(actor.getId(), organizationId);
        boolean manager = canManage(membership.getRole());
        boolean assignee = finding.getAssignedUser() != null && finding.getAssignedUser().getId().equals(actor.getId());
        if (!manager && !(isDeveloper(membership.getRole()) && assignee)) throw new AccessDeniedException("Finding update not permitted");
        if (status == FindingStatus.RISK_ACCEPTED && !canApproveRisk(membership.getRole()))
            throw new AccessDeniedException("Only security administrators can accept risk");
        if (!manager && status != FindingStatus.IN_PROGRESS && status != FindingStatus.PENDING_VERIFICATION)
            throw new AccessDeniedException("Developers can move assigned findings to in progress or pending verification");
        if (status == FindingStatus.RESOLVED && finding.isDetected())
            throw new IllegalArgumentException("A detected finding must be rescanned or explicitly risk accepted before resolution");
        if (status == FindingStatus.CLOSED && finding.isDetected())
            throw new IllegalArgumentException("A detected finding cannot be closed; rescan or accept the risk first");
        FindingStatus previous = finding.getStatus();
        finding.setStatus(status);
        audit.log(actor, "FINDING_STATUS_CHANGED", "finding=" + findingId + ", from=" + previous + ", to=" + status);
        return toDto(finding);
    }

    @Transactional
    public FindingDTO assign(AppUser actor, Long organizationId, Long findingId, Long targetUserId) {
        OrganizationMembership membership = requireMembership(actor.getId(), organizationId);
        if (!canManage(membership.getRole())) throw new AccessDeniedException("Finding assignment not permitted");
        VulnerabilityFinding finding = requireFinding(organizationId, findingId);
        OrganizationMembership targetMembership = requireMembership(targetUserId, organizationId);
        if (targetMembership.getRole() == MembershipRole.VIEWER || targetMembership.getRole() == MembershipRole.OWNER || targetMembership.getRole() == MembershipRole.ADMIN)
            throw new IllegalArgumentException("Assign findings to a developer or security team member");
        AppUser assignee = users.findById(targetUserId).orElseThrow(() -> new ResourceNotFoundException("Organization member not found"));
        finding.setAssignedUser(assignee);
        finding.setStatus(FindingStatus.ASSIGNED);
        audit.log(actor, "FINDING_ASSIGNED", "finding=" + findingId + ", assignee=" + targetUserId);
        audit.notify(assignee, "A vulnerability finding was assigned to you: " + finding.getVulnerability().getCveId());
        return toDto(finding);
    }

    private VulnerabilityFinding requireFinding(Long organizationId, Long id) {
        return findings.findByIdAndProjectOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Finding not found"));
    }
    private OrganizationMembership requireMembership(Long userId, Long organizationId) {
        return memberships.findByUserIdAndOrganizationId(userId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
    }
    private boolean isDeveloper(MembershipRole role) { return role == MembershipRole.DEVELOPER; }
    private boolean canManage(MembershipRole role) {
        return role == MembershipRole.OWNER || role == MembershipRole.ADMIN || role == MembershipRole.SECURITY_ADMIN || role == MembershipRole.SECURITY;
    }
    private boolean canApproveRisk(MembershipRole role) {
        return role == MembershipRole.OWNER || role == MembershipRole.ADMIN || role == MembershipRole.SECURITY_ADMIN || role == MembershipRole.SECURITY;
    }
    private FindingDTO toDto(VulnerabilityFinding f) {
        Vulnerability v = f.getVulnerability(); Dependency d = f.getDependency(); Project p = f.getProject();
        return new FindingDTO(f.getId(), p.getOrganization().getId(), p.getId(), p.getName(), d.getId(),
                d.getGroupId(), d.getArtifactId(), d.getVersion(), v.getCveId(), v.getCveId(), v.getDescription(),
                v.getSeverity(), v.getCvssScore(), v.getCvssVector(), f.getAffectedRange(), f.getFixedVersion(),
                f.getStatus(), v.getCweId(), v.getReferencesJson(), f.getAssignedUser() == null ? null : f.getAssignedUser().getId(),
                f.getAssignedUser() == null ? null : f.getAssignedUser().getUsername(), f.getFirstDetectedAt(),
                f.getLastDetectedAt(), f.getRemediationDeadline(), f.isDetected());
    }
}
