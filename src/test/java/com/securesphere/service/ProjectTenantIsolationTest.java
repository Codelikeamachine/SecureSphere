package com.securesphere.service;

import com.securesphere.dto.ProjectRequest;
import com.securesphere.dto.DependencyInputDTO;
import com.securesphere.exception.AuthenticationException;
import com.securesphere.exception.ResourceNotFoundException;
import com.securesphere.model.AppUser;
import com.securesphere.model.Dependency;
import com.securesphere.model.MembershipRole;
import com.securesphere.model.Organization;
import com.securesphere.model.OrganizationMembership;
import com.securesphere.model.Project;
import com.securesphere.model.Role;
import com.securesphere.repository.AppUserRepository;
import com.securesphere.repository.OrganizationMembershipRepository;
import com.securesphere.repository.OrganizationRepository;
import com.securesphere.repository.ProjectRepository;
import com.securesphere.repository.DependencyRepository;
import com.securesphere.repository.ScanHistoryRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ProjectTenantIsolationTest {

    @Autowired
    private ProjectService projectService;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private OrganizationMembershipRepository membershipRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private DependencyRepository dependencyRepository;

    @Autowired
    private ScanHistoryRepository scanHistoryRepository;

    @Autowired
    private VulnerabilityTrackingService trackingService;

    @Test
    void productAccessIsLimitedToOrganizationMembershipAndRole() {
        Organization northstar = saveOrganization("Northstar");
        Organization contoso = saveOrganization("Contoso");
        AppUser owner = saveUser("owner-northstar");
        AppUser developer = saveUser("developer-northstar");
        AppUser otherTenantUser = saveUser("owner-contoso");
        addMembership(owner, northstar, MembershipRole.OWNER);
        addMembership(developer, northstar, MembershipRole.DEVELOPER);
        addMembership(otherTenantUser, contoso, MembershipRole.OWNER);

        ProjectRequest productRequest = ProjectRequest.builder()
                .organizationId(northstar.getId())
                .name("Customer Portal")
                .build();
        var product = projectService.createProject(owner, productRequest);

        assertEquals(1, projectService.listProjects(owner, northstar.getId()).size());
        assertEquals(0, projectService.listProjects(developer, northstar.getId()).size());
        projectService.assignUserToProject(owner, developer, product.getId());
        assertEquals(1, projectService.listProjects(developer, northstar.getId()).size());
        projectService.unassignUserFromProject(owner, developer.getId(), product.getId());
        assertEquals(0, projectService.listProjects(developer, northstar.getId()).size());
        assertThrows(ResourceNotFoundException.class,
                () -> projectService.getProjectOrThrow(otherTenantUser, product.getId()));
        assertThrows(ResourceNotFoundException.class,
                () -> projectService.listProjects(otherTenantUser, northstar.getId()));
        assertThrows(AuthenticationException.class,
                () -> projectService.createProject(developer, productRequest));
    }

    @Test
    void manualDependencyScanInventoryIncludesExistingAndNewPackages() {
        Organization organization = saveOrganization("Inventory Workspace");
        AppUser owner = saveUser("inventory-owner");
        addMembership(owner, organization, MembershipRole.OWNER);
        var product = projectService.createProject(owner, ProjectRequest.builder()
                .organizationId(organization.getId()).name("Inventory Product").build());
        Project managedProject = projectRepository.findById(product.getId()).orElseThrow();
        Dependency previous = dependencyRepository.save(Dependency.builder()
                .groupId("Maven").artifactId("org.example:core").version("1.0.0").build());
        managedProject.getDependencies().add(previous);
        projectRepository.save(managedProject);

        var inventory = projectService.mergeManualInventory(owner, product.getId(), java.util.List.of(
                DependencyInputDTO.builder().groupId("org.example").artifactId("api").version("2.1.0").build()));

        assertEquals(2, inventory.size());
        assertEquals("org.example:core", inventory.get(0).getArtifactId());
        assertEquals("api", inventory.get(1).getArtifactId());
    }

    @Test
    void scanJobsPersistInputAndRecoverAfterWorkerLeaseExpires() {
        Organization organization = saveOrganization("Queue Workspace");
        AppUser owner = saveUser("queue-owner");
        addMembership(owner, organization, MembershipRole.OWNER);
        var product = projectService.createProject(owner, ProjectRequest.builder()
                .organizationId(organization.getId()).name("Queue Product").build());
        var input = DependencyInputDTO.builder().groupId("npm").artifactId("left-pad").version("1.3.0").build();

        var queued = trackingService.queueScan(owner, product.getId(), List.of(input));
        var claimed = trackingService.claimNextScan().orElseThrow();
        assertEquals(queued.getId(), claimed.scanId());
        assertEquals("left-pad", claimed.dependencies().get(0).getArtifactId());
        assertEquals("RUNNING", scanHistoryRepository.findById(queued.getId()).orElseThrow().getStatus());
        assertTrue(trackingService.claimNextScan().isEmpty());

        var running = scanHistoryRepository.findById(queued.getId()).orElseThrow();
        running.setHeartbeatAt(LocalDateTime.now().minusMinutes(2));
        scanHistoryRepository.save(running);
        assertEquals(1, trackingService.requeueExpiredScans(60));
        var recovered = trackingService.claimNextScan().orElseThrow();
        assertEquals(queued.getId(), recovered.scanId());
        assertEquals("left-pad", recovered.dependencies().get(0).getArtifactId());
        trackingService.completeScan(recovered.scanId(), List.of());
        var completed = scanHistoryRepository.findById(queued.getId()).orElseThrow();
        assertEquals("COMPLETED", completed.getStatus());
        assertNull(completed.getRequestJson());
    }

    private Organization saveOrganization(String name) {
        return organizationRepository.save(Organization.builder().name(name).build());
    }

    private AppUser saveUser(String username) {
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setEmail(username + "@example.test");
        user.setPasswordHash("test-hash");
        user.setRole(Role.VIEWER);
        return userRepository.save(user);
    }

    private void addMembership(AppUser user, Organization organization, MembershipRole role) {
        membershipRepository.save(OrganizationMembership.builder()
                .user(user)
                .organization(organization)
                .role(role)
                .build());
    }
}
