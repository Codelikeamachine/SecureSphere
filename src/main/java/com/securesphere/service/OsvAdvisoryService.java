package com.securesphere.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import com.securesphere.dto.DependencyInputDTO;
import com.securesphere.dto.ScanResultDTO;
import com.securesphere.model.Dependency;
import com.securesphere.model.Project;
import com.securesphere.model.Vulnerability;
import com.securesphere.repository.DependencyRepository;
import com.securesphere.repository.ProjectRepository;
import com.securesphere.repository.VulnerabilityRepository;
import com.securesphere.repository.VulnerabilityFindingRepository;
import com.securesphere.model.VulnerabilityFinding;
import com.securesphere.model.FindingStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.*;

@Service
public class OsvAdvisoryService {
    private static final int MAX_BATCH = 1000;
    private final RestClient http;
    private final ObjectMapper mapper;
    private final DependencyRepository dependencies;
    private final VulnerabilityRepository vulnerabilities;
    private final ProjectRepository projects;
    private final VulnerabilityFindingRepository findings;
    private final VulnerabilityTrackingService tracking;
    private final String baseUrl;

    public OsvAdvisoryService(RestClient http, ObjectMapper mapper, DependencyRepository dependencies,
                              VulnerabilityRepository vulnerabilities, ProjectRepository projects,
                              VulnerabilityFindingRepository findings, VulnerabilityTrackingService tracking,
                              @Value("${app.osv.base-url:https://api.osv.dev/v1}") String baseUrl) {
        this.http = http; this.mapper = mapper; this.dependencies = dependencies;
        this.vulnerabilities = vulnerabilities; this.projects = projects; this.findings = findings;
        this.tracking = tracking; this.baseUrl = baseUrl;
    }

    @Transactional
    public List<ScanResultDTO> scanAndStore(Long projectId, Long scanId, List<DependencyInputDTO> inputs) {
        Project project = projects.findById(projectId).orElseThrow();
        findings.findAllByProjectId(projectId).forEach(f -> {
            if (f.isDetected()) {
                f.setDetected(false);
                if (f.getStatus() != FindingStatus.RISK_ACCEPTED && f.getStatus() != FindingStatus.CLOSED) {
                    f.setStatus(FindingStatus.RESOLVED);
                }
            }
        });
        List<PackageRef> packages = inputs.stream().filter(Objects::nonNull)
                .filter(i -> has(i.getGroupId()) && has(i.getArtifactId()) && has(i.getVersion()))
                .map(i -> normalize(i)).collect(java.util.stream.Collectors.collectingAndThen(
                        java.util.stream.Collectors.toMap(PackageRef::key, p -> p, (a, b) -> a, LinkedHashMap::new),
                        m -> new ArrayList<>(m.values())));
        List<ScanResultDTO> results = new ArrayList<>();
        Set<Dependency> scannedDependencies = new HashSet<>();
        long[] lastHeartbeat = {System.nanoTime()};
        for (int start = 0; start < packages.size(); start += MAX_BATCH) {
            updateHeartbeatIfNeeded(scanId, lastHeartbeat);
            List<PackageRef> batch = packages.subList(start, Math.min(start + MAX_BATCH, packages.size()));
            ArrayNode queries = mapper.createArrayNode();
            for (PackageRef p : batch) {
                ObjectNode query = mapper.createObjectNode();
                ObjectNode pkg = query.putObject("package");
                pkg.put("name", p.name()); pkg.put("ecosystem", p.ecosystem()); query.put("version", p.version());
                queries.add(query);
            }
            ArrayNode osvResults = queryBatch(queries);
            for (int index = 0; index < batch.size(); index++) {
                PackageRef p = batch.get(index);
                Dependency dependency = dependencies.findByGroupIdAndArtifactIdAndVersion(p.ecosystem(), p.name(), p.version())
                        .orElseGet(() -> dependencies.save(Dependency.builder().groupId(p.ecosystem())
                                .artifactId(p.name()).version(p.version()).build()));
                if (!project.getDependencies().contains(dependency)) project.getDependencies().add(dependency);
                scannedDependencies.add(dependency);
                List<ScanResultDTO.ScanVulnerabilityDTO> matches = new ArrayList<>();
                JsonNode ids = osvResults.path(index).path("vulns");
                for (JsonNode idNode : ids) {
                    updateHeartbeatIfNeeded(scanId, lastHeartbeat);
                    String id = idNode.path("id").asText();
                    if (id.isBlank()) continue;
                    JsonNode advisory = getAdvisory(id);
                    Vulnerability vuln = persistAdvisory(advisory, p);
                    if (vuln == null) continue;
                    dependency.getVulnerabilities().add(vuln);
                    String fixed = fixedVersion(advisory, p);
                    String affected = affectedRange(advisory, p);
                    matches.add(ScanResultDTO.ScanVulnerabilityDTO.builder()
                            .dependencyId(dependency.getId()).vulnerabilityId(vuln.getId()).cveId(vuln.getCveId())
                            .description(vuln.getDescription()).severity(vuln.getSeverity())
                            .cvssScore(vuln.getCvssScore()).affectedVersionRange(affected).safeVersion(fixed).build());
                    VulnerabilityFinding finding = findings.findByProjectIdAndDependencyIdAndVulnerabilityId(
                                    projectId, dependency.getId(), vuln.getId())
                            .orElseGet(() -> {
                                VulnerabilityFinding created = new VulnerabilityFinding();
                                created.setProject(project); created.setDependency(dependency); created.setVulnerability(vuln);
                                created.setStatus(FindingStatus.OPEN);
                                return created;
                            });
                    finding.setDetected(true);
                    finding.setLastDetectedAt(java.time.LocalDateTime.now());
                    finding.setAffectedRange(affected);
                    finding.setFixedVersion(fixed);
                    finding.setLastScanId(scanId);
                    if (finding.getStatus() == FindingStatus.RESOLVED || finding.getStatus() == FindingStatus.CLOSED)
                        finding.setStatus(FindingStatus.REOPENED);
                    findings.save(finding);
                }
                dependencies.save(dependency);
                results.add(ScanResultDTO.builder().dependencyId(dependency.getId()).ecosystem(p.ecosystem())
                        .groupId(p.ecosystem()).artifactId(p.name()).version(p.version())
                        .hasVulnerability(!matches.isEmpty()).vulnerabilities(matches).build());
            }
        }
        // A successful manifest scan is a complete snapshot. Manual scans pass the merged
        // inventory so adding one package does not remove earlier package associations.
        project.getDependencies().clear();
        project.getDependencies().addAll(scannedDependencies);
        projects.save(project);
        return results;
    }

    private void updateHeartbeatIfNeeded(Long scanId, long[] lastHeartbeat) {
        long now = System.nanoTime();
        if (now - lastHeartbeat[0] >= java.time.Duration.ofSeconds(20).toNanos()) {
            tracking.heartbeat(scanId);
            lastHeartbeat[0] = now;
        }
    }

    private ArrayNode queryBatch(ArrayNode queries) {
        try {
            ObjectNode body = mapper.createObjectNode().set("queries", queries);
            HttpHeaders headers = new HttpHeaders(); headers.setContentType(MediaType.APPLICATION_JSON);
            ResponseEntity<JsonNode> response = http.post()
                    .uri(baseUrl + "/querybatch")
                    .headers(requestHeaders -> requestHeaders.addAll(headers))
                    .body(body)
                    .retrieve()
                    .toEntity(JsonNode.class);
            JsonNode result = response.getBody() == null ? null : response.getBody().path("results");
            if (result == null || !result.isArray() || result.size() != queries.size())
                throw new IllegalStateException("OSV returned an invalid batch response");
            return (ArrayNode) result;
        } catch (RestClientException | IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Vulnerability intelligence is temporarily unavailable", e);
        }
    }

    private JsonNode getAdvisory(String id) {
        try {
            JsonNode advisory = http.get()
                    .uri(baseUrl + "/vulns/{id}", id)
                    .retrieve()
                    .body(JsonNode.class);
            if (advisory == null || !advisory.isObject())
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "OSV returned an empty advisory");
            return advisory;
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not retrieve vulnerability details", e);
        }
    }

    private Vulnerability persistAdvisory(JsonNode advisory, PackageRef p) {
        if (advisory == null || !advisory.isObject() || !affects(advisory, p)) return null;
        String osvId = advisory.path("id").asText();
        String identifier = firstCve(advisory.path("aliases"));
        if (identifier == null) identifier = osvId;
        Vulnerability vuln = vulnerabilities.findByCveId(identifier).orElseGet(Vulnerability::new);
        vuln.setCveId(identifier);
        String description = advisory.path("details").asText("");
        if (description.isBlank()) description = advisory.path("summary").asText(osvId);
        vuln.setDescription(description);
        vuln.setAdvisorySource("OSV");
        String vector = advisory.path("severity").path(0).path("score").asText(null);
        vuln.setCvssVector(vector);
        Double cvss = cvssV3BaseScore(vector);
        vuln.setCvssScore(cvss);
        String severity = cvss == null
                ? advisory.path("database_specific").path("severity").asText("UNKNOWN")
                : severityFor(cvss);
        vuln.setSeverity(severity.toUpperCase(Locale.ROOT));
        JsonNode cweIds = advisory.path("database_specific").path("cwe_ids");
        vuln.setCweId(cweIds.isArray() && cweIds.size() > 0 ? cweIds.get(0).asText() : null);
        try { vuln.setReferencesJson(mapper.writeValueAsString(advisory.path("references"))); }
        catch (Exception e) { vuln.setReferencesJson("[]"); }
        vuln.setPublishedDate(parseDate(advisory.path("published").asText(null)));
        vuln.setLastModified(parseDate(advisory.path("modified").asText(null)) == null
                ? LocalDateTime.now() : parseDate(advisory.path("modified").asText(null)));
        return vulnerabilities.save(vuln);
    }

    private boolean affects(JsonNode advisory, PackageRef p) {
        for (JsonNode item : advisory.path("affected")) {
            JsonNode pkg = item.path("package");
            if (p.ecosystem().equalsIgnoreCase(pkg.path("ecosystem").asText())
                    && p.name().equalsIgnoreCase(pkg.path("name").asText())) return true;
        }
        return false;
    }

    private String fixedVersion(JsonNode advisory, PackageRef p) {
        for (JsonNode item : advisory.path("affected")) {
            JsonNode pkg = item.path("package");
            if (!p.ecosystem().equalsIgnoreCase(pkg.path("ecosystem").asText()) || !p.name().equalsIgnoreCase(pkg.path("name").asText())) continue;
            for (JsonNode range : item.path("ranges")) for (JsonNode event : range.path("events")) {
                String fixed = event.path("fixed").asText(); if (!fixed.isBlank()) return fixed;
            }
        }
        return null;
    }

    private String affectedRange(JsonNode advisory, PackageRef p) {
        for (JsonNode item : advisory.path("affected")) {
            JsonNode pkg = item.path("package");
            if (!p.ecosystem().equalsIgnoreCase(pkg.path("ecosystem").asText()) || !p.name().equalsIgnoreCase(pkg.path("name").asText())) continue;
            for (JsonNode range : item.path("ranges")) {
                List<String> events = new ArrayList<>();
                for (JsonNode event : range.path("events")) {
                    if (event.has("introduced")) events.add("introduced " + event.path("introduced").asText());
                    if (event.has("fixed")) events.add("fixed " + event.path("fixed").asText());
                    if (event.has("last_affected")) events.add("last affected " + event.path("last_affected").asText());
                }
                if (!events.isEmpty()) return range.path("type").asText() + ": " + String.join(", ", events);
            }
        }
        return null;
    }

    private String firstCve(JsonNode aliases) {
        for (JsonNode alias : aliases) { String id = alias.asText(); if (id.startsWith("CVE-")) return id; }
        return null;
    }
    private Double cvssV3BaseScore(String vector) {
        if (vector == null || !(vector.startsWith("CVSS:3.0/") || vector.startsWith("CVSS:3.1/"))) return null;
        Map<String, String> metrics = new HashMap<>();
        for (String part : vector.substring(vector.indexOf('/') + 1).split("/")) {
            String[] kv = part.split(":", 2); if (kv.length == 2) metrics.put(kv[0], kv[1]);
        }
        String scope = metrics.get("S");
        double av = weight(metrics.get("AV"), Map.of("N", .85, "A", .62, "L", .55, "P", .20));
        double ac = weight(metrics.get("AC"), Map.of("L", .77, "H", .44));
        double pr = weight(metrics.get("PR"), "C".equals(scope)
                ? Map.of("N", .85, "L", .68, "H", .50) : Map.of("N", .85, "L", .62, "H", .27));
        double ui = weight(metrics.get("UI"), Map.of("N", .85, "R", .62));
        double c = weight(metrics.get("C"), Map.of("H", .56, "L", .22, "N", 0.0));
        double i = weight(metrics.get("I"), Map.of("H", .56, "L", .22, "N", 0.0));
        double a = weight(metrics.get("A"), Map.of("H", .56, "L", .22, "N", 0.0));
        if (scope == null || av == 0 || ac == 0 || pr == 0 || ui == 0) return null;
        double impactSub = 1 - ((1 - c) * (1 - i) * (1 - a));
        double impact = "C".equals(scope)
                ? 7.52 * (impactSub - .029) - 3.25 * Math.pow(impactSub - .02, 15)
                : 6.42 * impactSub;
        if (impact <= 0) return 0.0;
        double exploitability = 8.22 * av * ac * pr * ui;
        double score = "C".equals(scope)
                ? Math.min(1.08 * (impact + exploitability), 10)
                : Math.min(impact + exploitability, 10);
        return Math.ceil((score - 1e-10) * 10) / 10.0;
    }
    private double weight(String key, Map<String, Double> values) { return values.getOrDefault(key, 0.0); }
    private String severityFor(Double score) {
        if (score == null) return "UNKNOWN";
        if (score >= 9) return "CRITICAL";
        if (score >= 7) return "HIGH";
        if (score >= 4) return "MEDIUM";
        return score > 0 ? "LOW" : "NONE";
    }
    private LocalDateTime parseDate(String value) {
        try { return value == null ? null : OffsetDateTime.parse(value).toLocalDateTime(); }
        catch (Exception ignored) { return null; }
    }
    private boolean has(String s) { return s != null && !s.isBlank(); }
    private PackageRef normalize(DependencyInputDTO i) {
        String ecosystem = i.getGroupId().trim();
        String name = i.getArtifactId().trim();
        String version = i.getVersion().trim();
        if (ecosystem.equalsIgnoreCase("npm") || ecosystem.equalsIgnoreCase("pypi") || ecosystem.equalsIgnoreCase("maven") || ecosystem.equalsIgnoreCase("go")) {
            ecosystem = ecosystem.equalsIgnoreCase("pypi") ? "PyPI" : ecosystem;
            if (ecosystem.equalsIgnoreCase("maven") && name.contains(":")) {
                String[] coordinate = name.split(":", 2); name = coordinate[0] + ":" + coordinate[1];
            }
            return new PackageRef(ecosystem, name, version);
        }
        ecosystem = "Maven";
        name = i.getGroupId().trim() + ":" + name;
        return new PackageRef(ecosystem, name, version);
    }
    private record PackageRef(String ecosystem, String name, String version) {
        String key() { return ecosystem.toLowerCase(Locale.ROOT) + ":" + name.toLowerCase(Locale.ROOT) + "@" + version; }
    }
}
