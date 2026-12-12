package com.securesphere.service;

import tools.jackson.databind.json.JsonMapper;
import com.securesphere.dto.DependencyInputDTO;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ManifestParserServiceTest {
    private final ManifestParserService parser = new ManifestParserService(new PomScannerService(), JsonMapper.builder().build());

    @Test
    void readsScopedAndTransitiveNpmLockPackages() throws Exception {
        String lock = """
                {"lockfileVersion":3,"packages":{"":{"name":"sample"},"node_modules/left-pad":{"version":"1.3.0"},"node_modules/@scope/lib":{"version":"2.0.1"}}}
                """;
        List<DependencyInputDTO> result = parser.parseNpmLock(new ByteArrayInputStream(lock.getBytes(StandardCharsets.UTF_8)));
        assertEquals(2, result.size());
        assertEquals("@scope/lib", result.get(1).getArtifactId());
    }

    @Test
    void readsOnlyPinnedPythonRequirements() throws Exception {
        String requirements = "requests==2.31.0\nflask>=2.0\n# comment\nDjango===4.2.2\n";
        List<DependencyInputDTO> result = parser.parseRequirements(new ByteArrayInputStream(requirements.getBytes(StandardCharsets.UTF_8)));
        assertEquals(2, result.size());
        assertEquals("PyPI", result.get(0).getGroupId());
        assertEquals("4.2.2", result.get(1).getVersion());
    }
}
