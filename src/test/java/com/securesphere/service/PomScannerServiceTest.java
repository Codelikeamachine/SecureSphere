package com.securesphere.service;

import com.securesphere.dto.DependencyInputDTO;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PomScannerServiceTest {

    private final PomScannerService pomScannerService = new PomScannerService();

    @Test
    void extractsVersionedDependenciesFromNamespacedPom() throws Exception {
        String pom = """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <dependencies>
                    <dependency>
                      <groupId>org.example</groupId>
                      <artifactId>example-library</artifactId>
                      <version>1.2.3</version>
                    </dependency>
                  </dependencies>
                </project>
                """;

        List<DependencyInputDTO> dependencies = pomScannerService.extractDependencies(
                new ByteArrayInputStream(pom.getBytes(StandardCharsets.UTF_8)));

        assertEquals(1, dependencies.size());
        assertEquals("org.example", dependencies.get(0).getGroupId());
        assertEquals("example-library", dependencies.get(0).getArtifactId());
        assertEquals("1.2.3", dependencies.get(0).getVersion());
    }

    @Test
    void rejectsPomFilesContainingDoctypeDeclarations() {
        String pom = "<!DOCTYPE project [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]><project><dependencies>&xxe;</dependencies></project>";
        assertThrows(org.dom4j.DocumentException.class, () -> pomScannerService.extractDependencies(
                new ByteArrayInputStream(pom.getBytes(StandardCharsets.UTF_8))));
    }
}
