package com.vultracker.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vultracker.dto.DependencyInputDTO;
import org.springframework.stereotype.Service;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ManifestParserService {
    private static final Pattern PINNED = Pattern.compile("^\\s*([A-Za-z0-9_.-]+)\\s*===?\\s*([A-Za-z0-9_.+!-]+)(?:\\s*;.*)?$");
    private final PomScannerService pomScanner;
    private final ObjectMapper mapper;

    public ManifestParserService(PomScannerService pomScanner, ObjectMapper mapper) {
        this.pomScanner = pomScanner; this.mapper = mapper;
    }

    public List<DependencyInputDTO> parse(String filename, InputStream input) throws IOException, org.dom4j.DocumentException {
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        if (name.endsWith("pom.xml")) return pomScanner.extractDependencies(input);
        if (name.endsWith("package-lock.json")) return parseNpmLock(input);
        if (name.endsWith("requirements.txt")) return parseRequirements(input);
        throw new IllegalArgumentException("Supported manifests: pom.xml, package-lock.json, requirements.txt");
    }

    public List<DependencyInputDTO> parseNpmLock(InputStream input) throws IOException {
        JsonNode root = mapper.readTree(input);
        JsonNode packages = root.path("packages");
        if (packages.isObject()) {
            List<DependencyInputDTO> result = new ArrayList<>();
            packages.fields().forEachRemaining(entry -> {
                String path = entry.getKey(); JsonNode details = entry.getValue();
                if (path.isBlank() || !path.contains("node_modules/")) return;
                String packageName = path.substring(path.lastIndexOf("node_modules/") + 13);
                String version = details.path("version").asText("");
                if (!packageName.isBlank() && !version.isBlank()) result.add(input("npm", packageName, version));
            });
            return deduplicate(result);
        }
        List<DependencyInputDTO> result = new ArrayList<>();
        collectNpmV1(root.path("dependencies"), result);
        return deduplicate(result);
    }

    public List<DependencyInputDTO> parseRequirements(InputStream input) throws IOException {
        List<DependencyInputDTO> result = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                String trimmed = line.trim();
                if (trimmed.isBlank() || trimmed.startsWith("#") || trimmed.startsWith("-")) continue;
                Matcher matcher = PINNED.matcher(trimmed);
                if (matcher.matches()) result.add(input("PyPI", matcher.group(1), matcher.group(2)));
            }
        }
        return deduplicate(result);
    }

    private void collectNpmV1(JsonNode dependencies, List<DependencyInputDTO> out) {
        if (!dependencies.isObject()) return;
        dependencies.fields().forEachRemaining(entry -> {
            String version = entry.getValue().path("version").asText("");
            if (!version.isBlank()) out.add(input("npm", entry.getKey(), version));
            collectNpmV1(entry.getValue().path("dependencies"), out);
        });
    }
    private List<DependencyInputDTO> deduplicate(List<DependencyInputDTO> items) {
        Map<String, DependencyInputDTO> unique = new LinkedHashMap<>();
        for (DependencyInputDTO i : items) unique.putIfAbsent(i.getGroupId().toLowerCase(Locale.ROOT) + ":" + i.getArtifactId().toLowerCase(Locale.ROOT) + "@" + i.getVersion(), i);
        return new ArrayList<>(unique.values());
    }
    private DependencyInputDTO input(String ecosystem, String artifact, String version) {
        return DependencyInputDTO.builder().groupId(ecosystem).artifactId(artifact).version(version).build();
    }
}
