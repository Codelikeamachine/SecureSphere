package com.securesphere.service;

import com.securesphere.exception.ResourceNotFoundException;
import com.securesphere.model.AppUser;
import com.securesphere.model.Dependency;
import com.securesphere.model.Organization;
import com.securesphere.model.OrganizationMembership;
import com.securesphere.model.Project;
import com.securesphere.repository.OrganizationMembershipRepository;
import com.securesphere.repository.ProjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ScheduledScanServiceTest {
    private ProjectRepository projects;
    private OrganizationMembershipRepository memberships;
    private VulnerabilityTrackingService tracking;
    private ScheduledScanService service;

    @BeforeEach
    void setUp() {
        projects = mock(ProjectRepository.class);
        memberships = mock(OrganizationMembershipRepository.class);
        tracking = mock(VulnerabilityTrackingService.class);
        service = new ScheduledScanService(projects, memberships, tracking);
    }

    @Test
    void returnsProjectIdsFromRepository() {
        when(projects.findAllProjectIds()).thenReturn(List.of(3L, 5L));

        assertEquals(List.of(3L, 5L), service.projectIds());
    }

    @Test
    void reportsMissingProduct() {
        when(projects.findById(7L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.queueDailyScan(7L));
        verify(memberships, never()).findFirstByOrganizationIdOrderByCreatedAtAsc(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void skipsProductsWithoutDependencies() {
        Project project = mock(Project.class);
        when(projects.findById(7L)).thenReturn(Optional.of(project));
        when(project.getDependencies()).thenReturn(Set.of());

        assertFalse(service.queueDailyScan(7L));
        verify(memberships, never()).findFirstByOrganizationIdOrderByCreatedAtAsc(org.mockito.ArgumentMatchers.any());
        verify(tracking, never()).queueScan(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void reportsProductsWithoutAnOrganizationMember() {
        Project project = mock(Project.class);
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(11L);
        when(project.getOrganization()).thenReturn(organization);
        when(project.getDependencies()).thenReturn(Set.of(Dependency.builder()
                .groupId("npm").artifactId("react").version("18.0.0").build()));
        when(projects.findById(7L)).thenReturn(Optional.of(project));
        when(memberships.findFirstByOrganizationIdOrderByCreatedAtAsc(11L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.queueDailyScan(7L));
    }

    @Test
    void queuesTheStoredProductInventoryForItsFirstMember() {
        AppUser user = mock(AppUser.class);
        Organization organization = mock(Organization.class);
        when(organization.getId()).thenReturn(11L);
        Project project = mock(Project.class);
        when(project.getOrganization()).thenReturn(organization);
        when(project.getDependencies()).thenReturn(Set.of(Dependency.builder()
                .groupId("npm").artifactId("react").version("18.0.0").build()));
        when(projects.findById(7L)).thenReturn(Optional.of(project));
        when(memberships.findFirstByOrganizationIdOrderByCreatedAtAsc(11L))
                .thenReturn(Optional.of(OrganizationMembership.builder().user(user).build()));

        assertTrue(service.queueDailyScan(7L));

        var inventory = org.mockito.ArgumentCaptor.forClass(List.class);
        verify(tracking).queueScan(org.mockito.ArgumentMatchers.eq(user), org.mockito.ArgumentMatchers.eq(7L), inventory.capture());
        assertEquals(1, inventory.getValue().size());
        assertEquals("react", ((com.securesphere.dto.DependencyInputDTO) inventory.getValue().get(0)).getArtifactId());
    }
}
