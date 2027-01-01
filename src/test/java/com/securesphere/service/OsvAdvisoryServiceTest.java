package com.securesphere.service;

import com.securesphere.model.Dependency;
import com.securesphere.model.FindingStatus;
import com.securesphere.model.Project;
import com.securesphere.model.VulnerabilityFinding;
import com.securesphere.repository.DependencyRepository;
import com.securesphere.repository.ProjectRepository;
import com.securesphere.repository.VulnerabilityFindingRepository;
import com.securesphere.repository.VulnerabilityRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OsvAdvisoryServiceTest {

    @Test
    void successfulSnapshotResolvesFindingsThatAreNoLongerDetected() {
        ProjectRepository projects = mock(ProjectRepository.class);
        VulnerabilityFindingRepository findings = mock(VulnerabilityFindingRepository.class);
        Project project = Project.builder().id(12L).name("Inventory").build();
        Dependency dependency = Dependency.builder().groupId("npm").artifactId("old-package").version("1.0.0").build();
        project.getDependencies().add(dependency);
        VulnerabilityFinding finding = new VulnerabilityFinding();
        finding.setProject(project);
        finding.setDependency(dependency);
        finding.setDetected(true);
        finding.setStatus(FindingStatus.IN_PROGRESS);
        when(projects.findById(12L)).thenReturn(Optional.of(project));
        when(findings.findAllByProjectId(12L)).thenReturn(List.of(finding));

        OsvAdvisoryService service = new OsvAdvisoryService(mock(RestClient.class), new ObjectMapper(),
                mock(DependencyRepository.class), mock(VulnerabilityRepository.class), projects, findings,
                mock(VulnerabilityTrackingService.class),
                "https://osv.invalid/v1");
        service.scanAndStore(12L, 44L, List.of());

        assertFalse(finding.isDetected());
        assertEquals(FindingStatus.RESOLVED, finding.getStatus());
        assertEquals(0, project.getDependencies().size());
    }
}
