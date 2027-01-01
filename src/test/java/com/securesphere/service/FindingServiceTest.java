package com.securesphere.service;

import com.securesphere.dto.ProjectDTO;
import com.securesphere.exception.ResourceNotFoundException;
import com.securesphere.model.AppUser;
import com.securesphere.model.Dependency;
import com.securesphere.model.FindingStatus;
import com.securesphere.model.MembershipRole;
import com.securesphere.model.Organization;
import com.securesphere.model.OrganizationMembership;
import com.securesphere.model.Project;
import com.securesphere.model.Vulnerability;
import com.securesphere.model.VulnerabilityFinding;
import com.securesphere.repository.AppUserRepository;
import com.securesphere.repository.OrganizationMembershipRepository;
import com.securesphere.repository.VulnerabilityFindingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FindingServiceTest {
    private VulnerabilityFindingRepository findings;
    private OrganizationMembershipRepository memberships;
    private AppUserRepository users;
    private ProjectService projectService;
    private AuditService audit;
    private FindingService service;
    private Organization organization;
    private Project project;
    private Dependency dependency;
    private Vulnerability vulnerability;
    private VulnerabilityFinding finding;
    private AppUser owner;
    private AppUser developer;

    @BeforeEach
    void setUp() {
        findings = mock(VulnerabilityFindingRepository.class);
        memberships = mock(OrganizationMembershipRepository.class);
        users = mock(AppUserRepository.class);
        projectService = mock(ProjectService.class);
        audit = mock(AuditService.class);
        service = new FindingService(findings, memberships, users, projectService, audit);
        organization = Organization.builder().id(10L).name("Acme").build();
        project = Project.builder().id(20L).name("Portal").organization(organization).build();
        dependency = Dependency.builder().id(30L).groupId("npm").artifactId("react").version("18.0.0").build();
        vulnerability = new Vulnerability();
        vulnerability.setId(40L);
        vulnerability.setCveId("CVE-2026-1234");
        vulnerability.setDescription("Example advisory");
        vulnerability.setSeverity("HIGH");
        vulnerability.setCvssScore(7.5);
        vulnerability.setCvssVector("CVSS:3.1/example");
        vulnerability.setCweId("CWE-79");
        vulnerability.setReferencesJson("[]");
        owner = user(1L, "owner");
        developer = user(2L, "dev");
        finding = finding(50L, FindingStatus.OPEN, true, null);
    }

    @Test
    void listsManagerFindingsOnlyInsideProjectsVisibleToUser() {
        Project hiddenProject = Project.builder().id(21L).name("Hidden").organization(organization).build();
        VulnerabilityFinding hidden = finding(51L, FindingStatus.OPEN, true, null);
        hidden.setProject(hiddenProject);
        when(memberships.findByUserIdAndOrganizationId(1L, 10L)).thenReturn(Optional.of(
                membership(owner, MembershipRole.ADMIN)));
        when(projectService.listProjects(owner, 10L)).thenReturn(List.of(ProjectDTO.builder().id(20L).build()));
        when(findings.findAllByProjectOrganizationIdOrderByLastDetectedAtDesc(10L)).thenReturn(List.of(finding, hidden));

        var result = service.list(owner, 10L);

        assertEquals(1, result.size());
        assertEquals("CVE-2026-1234", result.get(0).cveId());
        assertEquals("Portal", result.get(0).productName());
        assertEquals("react", result.get(0).packageName());
        assertNull(result.get(0).assignedUsername());
    }

    @Test
    void developerListsOnlyVisibleFindingsAssignedToThem() {
        finding.setAssignedUser(developer);
        VulnerabilityFinding assignedToOther = finding(51L, FindingStatus.OPEN, true, owner);
        when(memberships.findByUserIdAndOrganizationId(2L, 10L)).thenReturn(Optional.of(
                membership(developer, MembershipRole.DEVELOPER)));
        when(projectService.listProjects(developer, 10L)).thenReturn(List.of(ProjectDTO.builder().id(20L).build()));
        when(findings.findAllByProjectOrganizationIdOrderByLastDetectedAtDesc(10L))
                .thenReturn(List.of(finding, assignedToOther));

        var result = service.list(developer, 10L);

        assertEquals(1, result.size());
        assertEquals("dev", result.get(0).assignedUsername());
        when(memberships.findByUserIdAndOrganizationId(2L, 10L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.list(developer, 10L));
    }

    @Test
    void managersCanApproveRiskAndAuditStatusChange() {
        when(findings.findByIdAndProjectOrganizationId(50L, 10L)).thenReturn(Optional.of(finding));
        when(memberships.findByUserIdAndOrganizationId(1L, 10L)).thenReturn(Optional.of(
                membership(owner, MembershipRole.SECURITY_ADMIN)));

        var result = service.changeStatus(owner, 10L, 50L, FindingStatus.RISK_ACCEPTED);

        assertEquals(FindingStatus.RISK_ACCEPTED, result.status());
        verify(audit).log(owner, "FINDING_STATUS_CHANGED", "finding=50, from=OPEN, to=RISK_ACCEPTED");
    }

    @Test
    void assignedDeveloperCanProgressFindingButCannotResolveOrCloseIt() {
        finding.setAssignedUser(developer);
        when(findings.findByIdAndProjectOrganizationId(50L, 10L)).thenReturn(Optional.of(finding));
        when(memberships.findByUserIdAndOrganizationId(2L, 10L)).thenReturn(Optional.of(
                membership(developer, MembershipRole.DEVELOPER)));

        assertEquals(FindingStatus.IN_PROGRESS,
                service.changeStatus(developer, 10L, 50L, FindingStatus.IN_PROGRESS).status());
        assertThrows(AccessDeniedException.class,
                () -> service.changeStatus(developer, 10L, 50L, FindingStatus.OPEN));
        assertThrows(AccessDeniedException.class,
                () -> service.changeStatus(developer, 10L, 50L, FindingStatus.RISK_ACCEPTED));

        finding.setAssignedUser(owner);
        assertThrows(AccessDeniedException.class,
                () -> service.changeStatus(developer, 10L, 50L, FindingStatus.PENDING_VERIFICATION));
    }

    @Test
    void detectedFindingsCannotBeResolvedOrClosedUntilTheyAreNoLongerDetected() {
        when(findings.findByIdAndProjectOrganizationId(50L, 10L)).thenReturn(Optional.of(finding));
        when(memberships.findByUserIdAndOrganizationId(1L, 10L)).thenReturn(Optional.of(
                membership(owner, MembershipRole.OWNER)));

        assertThrows(IllegalArgumentException.class,
                () -> service.changeStatus(owner, 10L, 50L, FindingStatus.RESOLVED));
        assertThrows(IllegalArgumentException.class,
                () -> service.changeStatus(owner, 10L, 50L, FindingStatus.CLOSED));
        finding.setDetected(false);
        assertEquals(FindingStatus.CLOSED, service.changeStatus(owner, 10L, 50L, FindingStatus.CLOSED).status());
    }

    @Test
    void statusChangeRequiresMembershipAndFinding() {
        when(findings.findByIdAndProjectOrganizationId(50L, 10L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> service.changeStatus(owner, 10L, 50L, FindingStatus.OPEN));
        when(findings.findByIdAndProjectOrganizationId(50L, 10L)).thenReturn(Optional.of(finding));
        when(memberships.findByUserIdAndOrganizationId(1L, 10L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> service.changeStatus(owner, 10L, 50L, FindingStatus.OPEN));
    }

    @Test
    void managersCanAssignDeveloperAndSendAuditAndNotification() {
        OrganizationMembership devMembership = membership(developer, MembershipRole.DEVELOPER);
        when(memberships.findByUserIdAndOrganizationId(1L, 10L)).thenReturn(Optional.of(
                membership(owner, MembershipRole.ADMIN)));
        when(memberships.findByUserIdAndOrganizationId(2L, 10L)).thenReturn(Optional.of(devMembership));
        when(findings.findByIdAndProjectOrganizationId(50L, 10L)).thenReturn(Optional.of(finding));
        when(users.findById(2L)).thenReturn(Optional.of(developer));

        var result = service.assign(owner, 10L, 50L, 2L);

        assertEquals("dev", result.assignedUsername());
        assertEquals(FindingStatus.ASSIGNED, result.status());
        verify(audit).log(owner, "FINDING_ASSIGNED", "finding=50, assignee=2");
        verify(audit).notify(developer, "A vulnerability finding was assigned to you: CVE-2026-1234");
    }

    @Test
    void assignmentRejectsNonManagersInvalidTargetRolesAndUnknownMembers() {
        when(memberships.findByUserIdAndOrganizationId(1L, 10L)).thenReturn(Optional.of(
                membership(owner, MembershipRole.DEVELOPER)));
        assertThrows(AccessDeniedException.class, () -> service.assign(owner, 10L, 50L, 2L));

        when(memberships.findByUserIdAndOrganizationId(1L, 10L)).thenReturn(Optional.of(
                membership(owner, MembershipRole.OWNER)));
        when(findings.findByIdAndProjectOrganizationId(50L, 10L)).thenReturn(Optional.of(finding));
        for (MembershipRole role : List.of(MembershipRole.VIEWER, MembershipRole.OWNER, MembershipRole.ADMIN)) {
            when(memberships.findByUserIdAndOrganizationId(2L, 10L)).thenReturn(Optional.of(membership(developer, role)));
            assertThrows(IllegalArgumentException.class, () -> service.assign(owner, 10L, 50L, 2L));
        }
        when(memberships.findByUserIdAndOrganizationId(2L, 10L)).thenReturn(Optional.of(
                membership(developer, MembershipRole.DEVELOPER)));
        when(users.findById(2L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.assign(owner, 10L, 50L, 2L));
    }

    private VulnerabilityFinding finding(Long id, FindingStatus status, boolean detected, AppUser assignee) {
        VulnerabilityFinding result = new VulnerabilityFinding();
        ReflectionTestUtils.setField(result, "id", id);
        result.setProject(project);
        result.setDependency(dependency);
        result.setVulnerability(vulnerability);
        result.setStatus(status);
        result.setDetected(detected);
        result.setAssignedUser(assignee);
        result.setAffectedRange("introduced 18.0");
        result.setFixedVersion("19.0.0");
        result.setLastDetectedAt(LocalDateTime.now());
        result.setRemediationDeadline(LocalDateTime.now().plusDays(30));
        return result;
    }

    private OrganizationMembership membership(AppUser user, MembershipRole role) {
        return OrganizationMembership.builder().organization(organization).user(user).role(role).build();
    }

    private static AppUser user(Long id, String username) {
        AppUser user = new AppUser();
        user.setId(id);
        user.setUsername(username);
        return user;
    }
}
