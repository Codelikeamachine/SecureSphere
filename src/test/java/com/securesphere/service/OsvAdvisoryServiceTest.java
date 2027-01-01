package com.securesphere.service;

import com.securesphere.model.Dependency;
import com.securesphere.model.FindingStatus;
import com.securesphere.model.Project;
import com.securesphere.model.Vulnerability;
import com.securesphere.model.VulnerabilityFinding;
import com.securesphere.dto.DependencyInputDTO;
import com.securesphere.repository.DependencyRepository;
import com.securesphere.repository.ProjectRepository;
import com.securesphere.repository.VulnerabilityFindingRepository;
import com.securesphere.repository.VulnerabilityRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.eq;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OsvAdvisoryServiceTest {

    @Test
    void scansNormalizedPackagesPersistsAdvisoryAndReopensFinding() {
        String baseUrl = "https://osv.example/v1";
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(baseUrl + "/querybatch"))
                .andRespond(withSuccess("""
                        {"results":[{"vulns":[{"id":"OSV-2026-1"}]}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(baseUrl + "/vulns/OSV-2026-1"))
                .andRespond(withSuccess("""
                        {
                          "id":"OSV-2026-1",
                          "aliases":["GHSA-example", "CVE-2026-9999"],
                          "summary":"Example advisory",
                          "details":"Detailed advisory text",
                          "affected":[{"package":{"ecosystem":"Maven","name":"org.example:demo"},
                            "ranges":[{"type":"ECOSYSTEM","events":[{"introduced":"0"},{"fixed":"2.0.0"}]}]}],
                          "severity":[{"type":"CVSS_V3", "score":"CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H"}],
                          "database_specific":{"cwe_ids":["CWE-79"]},
                          "references":[{"type":"ADVISORY","url":"https://example.test/advisory"}],
                          "published":"2026-01-02T00:00:00Z",
                          "modified":"2026-01-03T00:00:00Z"
                        }
                        """, MediaType.APPLICATION_JSON));

        ProjectRepository projects = mock(ProjectRepository.class);
        DependencyRepository dependencies = mock(DependencyRepository.class);
        VulnerabilityRepository vulnerabilities = mock(VulnerabilityRepository.class);
        VulnerabilityFindingRepository findings = mock(VulnerabilityFindingRepository.class);
        Project project = Project.builder().id(12L).name("Inventory").build();
        when(projects.findById(12L)).thenReturn(Optional.of(project));
        when(findings.findAllByProjectId(12L)).thenReturn(List.of());
        when(dependencies.findByGroupIdAndArtifactIdAndVersion("Maven", "org.example:demo", "1.0.0"))
                .thenReturn(Optional.empty());
        when(dependencies.save(any(Dependency.class))).thenAnswer(call -> {
            Dependency dependency = call.getArgument(0);
            dependency.setId(50L);
            return dependency;
        });
        when(vulnerabilities.findByCveId("CVE-2026-9999")).thenReturn(Optional.empty());
        when(vulnerabilities.save(any(Vulnerability.class))).thenAnswer(call -> {
            Vulnerability vulnerability = call.getArgument(0);
            vulnerability.setId(60L);
            return vulnerability;
        });
        when(findings.findByProjectIdAndDependencyIdAndVulnerabilityId(12L, 50L, 60L))
                .thenReturn(Optional.empty());
        when(findings.save(any(VulnerabilityFinding.class))).thenAnswer(call -> call.getArgument(0));

        OsvAdvisoryService service = new OsvAdvisoryService(builder.build(), new ObjectMapper(), dependencies,
                vulnerabilities, projects, findings, mock(VulnerabilityTrackingService.class), baseUrl);
        List<DependencyInputDTO> inputs = java.util.Arrays.asList(
                DependencyInputDTO.builder().groupId(" maven ").artifactId(" org.example:demo ").version(" 1.0.0 ").build(),
                DependencyInputDTO.builder().groupId("maven").artifactId("org.example:demo").version("1.0.0").build(),
                null,
                DependencyInputDTO.builder().groupId(" ").artifactId("ignored").version("1").build());

        var results = service.scanAndStore(12L, 44L, inputs);

        server.verify();
        assertEquals(1, results.size());
        assertTrue(results.get(0).isHasVulnerability());
        assertEquals("org.example:demo", results.get(0).getArtifactId());
        assertEquals(1, results.get(0).getVulnerabilities().size());
        assertEquals("CVE-2026-9999", results.get(0).getVulnerabilities().get(0).getCveId());
        assertEquals("2.0.0", results.get(0).getVulnerabilities().get(0).getSafeVersion());
        assertEquals(9.8, results.get(0).getVulnerabilities().get(0).getCvssScore());
        assertEquals("CRITICAL", results.get(0).getVulnerabilities().get(0).getSeverity());
        assertEquals(1, project.getDependencies().size());
        verify(projects).save(project);
        var savedVulnerability = org.mockito.ArgumentCaptor.forClass(Vulnerability.class);
        verify(vulnerabilities).save(savedVulnerability.capture());
        assertEquals("OSV", savedVulnerability.getValue().getAdvisorySource());
        assertEquals("CWE-79", savedVulnerability.getValue().getCweId());
        assertTrue(savedVulnerability.getValue().getReferencesJson().contains("example.test"));
        var savedFinding = org.mockito.ArgumentCaptor.forClass(VulnerabilityFinding.class);
        verify(findings).save(savedFinding.capture());
        assertEquals(FindingStatus.OPEN, savedFinding.getValue().getStatus());
        assertTrue(savedFinding.getValue().isDetected());
        assertEquals(44L, savedFinding.getValue().getLastScanId());
        assertTrue(savedFinding.getValue().getAffectedRange().contains("fixed 2.0.0"));
    }

    @Test
    void malformedBatchResponseIsReportedAsGatewayFailure() {
        String baseUrl = "https://osv.example/v1";
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(baseUrl + "/querybatch"))
                .andRespond(withSuccess("{\"results\":[]}", MediaType.APPLICATION_JSON));
        Project project = Project.builder().id(12L).name("Inventory").build();
        ProjectRepository projects = mock(ProjectRepository.class);
        when(projects.findById(12L)).thenReturn(Optional.of(project));
        OsvAdvisoryService service = new OsvAdvisoryService(builder.build(), new ObjectMapper(),
                mock(DependencyRepository.class), mock(VulnerabilityRepository.class), projects,
                mockFindings(), mock(VulnerabilityTrackingService.class), baseUrl);

        var error = org.junit.jupiter.api.Assertions.assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> service.scanAndStore(12L, 44L, List.of(DependencyInputDTO.builder()
                        .groupId("npm").artifactId("demo").version("1").build())));

        assertEquals(502, error.getStatusCode().value());
    }

    private static VulnerabilityFindingRepository mockFindings() {
        VulnerabilityFindingRepository findings = mock(VulnerabilityFindingRepository.class);
        when(findings.findAllByProjectId(any())).thenReturn(List.of());
        return findings;
    }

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
