package com.securesphere.service;

import com.securesphere.model.Dependency;
import com.securesphere.model.Project;
import com.securesphere.model.Vulnerability;
import com.securesphere.repository.DependencyRepository;
import com.securesphere.repository.ProjectRepository;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PomIngestionServiceTest {
    @Test
    void ingestsCompleteDependenciesAttachesAdvisoriesAndSkipsIncompleteEntries() throws Exception {
        Project project = Project.builder().id(8L).name("Portal").build();
        ProjectRepository projects = mock(ProjectRepository.class);
        DependencyRepository dependencies = mock(DependencyRepository.class);
        NvdService nvd = mock(NvdService.class);
        when(projects.findById(8L)).thenReturn(Optional.of(project));
        Dependency existing = Dependency.builder().id(11L).groupId("org.example").artifactId("first").version("1.0").build();
        when(dependencies.findByGroupIdAndArtifactIdAndVersion("org.example", "first", "1.0"))
                .thenReturn(Optional.of(existing));
        when(dependencies.findByGroupIdAndArtifactIdAndVersion("org.example", "second", "2.0"))
                .thenReturn(Optional.empty());
        when(dependencies.save(any(Dependency.class))).thenAnswer(call -> {
            Dependency dependency = call.getArgument(0);
            if (dependency.getId() == null) dependency.setId(12L);
            return dependency;
        });
        Vulnerability advisory = new Vulnerability();
        advisory.setCveId("CVE-2026-5678");
        when(nvd.fetchVulnerabilities(any())).thenReturn(List.of(advisory));
        String pom = """
                <project><dependencies>
                  <dependency><groupId>org.example</groupId><artifactId>first</artifactId><version>1.0</version></dependency>
                  <dependency><groupId>org.example</groupId><artifactId>second</artifactId><version>2.0</version></dependency>
                  <dependency><groupId>org.example</groupId><artifactId>missing-version</artifactId></dependency>
                </dependencies></project>
                """;
        var file = new MockMultipartFile("file", "pom.xml", "application/xml", pom.getBytes());
        PomIngestionService service = new PomIngestionService(dependencies, projects, nvd);

        List<Dependency> result = service.ingestPom(file, 8L);

        assertEquals(2, result.size());
        assertEquals(2, project.getDependencies().size());
        assertTrue(existing.getVulnerabilities().contains(advisory));
        verify(projects).save(project);
        var cpes = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(nvd, times(2)).fetchVulnerabilities(cpes.capture());
        assertTrue(cpes.getAllValues().contains("cpe:2.3:a:org:example:first:1.0"));
    }

    @Test
    void rejectsExternalEntityDocumentInsteadOfReadingLocalFiles() {
        ProjectRepository projects = mock(ProjectRepository.class);
        DependencyRepository dependencies = mock(DependencyRepository.class);
        NvdService nvd = mock(NvdService.class);
        when(projects.findById(8L)).thenReturn(Optional.of(Project.builder().id(8L).name("Portal").build()));
        String malicious = """
                <!DOCTYPE project [<!ENTITY xxe SYSTEM "file:///C:/Windows/win.ini">]>
                <project><dependencies><dependency><groupId>org.example</groupId><artifactId>&xxe;</artifactId><version>1</version></dependency></dependencies></project>
                """;
        var file = new MockMultipartFile("file", "pom.xml", "application/xml", malicious.getBytes());
        PomIngestionService service = new PomIngestionService(dependencies, projects, nvd);

        assertThrows(Exception.class, () -> service.ingestPom(file, 8L));

        verifyNoInteractions(nvd);
        verify(dependencies, never()).save(any());
    }

    @Test
    void rejectsUnknownProjectBeforeParsingManifest() {
        ProjectRepository projects = mock(ProjectRepository.class);
        when(projects.findById(8L)).thenReturn(Optional.empty());
        PomIngestionService service = new PomIngestionService(mock(DependencyRepository.class), projects,
                mock(NvdService.class));
        var file = new MockMultipartFile("file", "pom.xml", "application/xml", "<project/>".getBytes());

        assertThrows(RuntimeException.class, () -> service.ingestPom(file, 8L));
    }
}
