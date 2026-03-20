package com.vultracker.service;

import com.vultracker.dto.DependencyInputDTO;
import com.vultracker.dto.ScanResultDTO;
import com.vultracker.model.CVEVulnerability;
import com.vultracker.model.Dependency;
import com.vultracker.model.DependencyVulnerability;
import com.vultracker.repository.CVEVulnerabilityRepository;
import com.vultracker.repository.DependencyRepository;
import com.vultracker.repository.DependencyVulnerabilityRepository;
import org.dom4j.Document;
import org.dom4j.DocumentException;
import org.dom4j.Element;
import org.dom4j.Node;
import org.dom4j.io.SAXReader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class PomScannerService {

    private final DependencyRepository dependencyRepository;
    private final DependencyVulnerabilityRepository dependencyVulnerabilityRepository;
    private final CVEVulnerabilityRepository cveVulnerabilityRepository;
    private final NvdClientService nvdClientService;

    public PomScannerService(DependencyRepository dependencyRepository,
                             DependencyVulnerabilityRepository dependencyVulnerabilityRepository,
                             CVEVulnerabilityRepository cveVulnerabilityRepository,
                             NvdClientService nvdClientService) {
        this.dependencyRepository = dependencyRepository;
        this.dependencyVulnerabilityRepository = dependencyVulnerabilityRepository;
        this.cveVulnerabilityRepository = cveVulnerabilityRepository;
        this.nvdClientService = nvdClientService;
    }

    public List<DependencyInputDTO> extractDependencies(InputStream pomXmlStream) throws DocumentException {
        SAXReader reader = new SAXReader();
        Document document = reader.read(pomXmlStream);
        List<Node> dependencyNodes = document.selectNodes(
                "/*[local-name()='project']/*[local-name()='dependencies']/*[local-name()='dependency']"
        );

        List<DependencyInputDTO> dependencies = new ArrayList<>();
        for (Node node : dependencyNodes) {
            if (!(node instanceof Element dependencyElement)) {
                continue;
            }
            String groupId = dependencyElement.elementTextTrim("groupId");
            String artifactId = dependencyElement.elementTextTrim("artifactId");
            String version = dependencyElement.elementTextTrim("version");
            if (StringUtils.hasText(groupId) && StringUtils.hasText(artifactId) && StringUtils.hasText(version)) {
                dependencies.add(DependencyInputDTO.builder()
                        .groupId(groupId.trim())
                        .artifactId(artifactId.trim())
                        .version(version.trim())
                        .build());
            }
        }
        return dependencies;
    }

    @Transactional
    public List<ScanResultDTO> scanDependencies(List<DependencyInputDTO> requestedDependencies) {
        Map<String, DependencyInputDTO> normalized = new LinkedHashMap<>();
        for (DependencyInputDTO dependency : requestedDependencies) {
            if (dependency == null || !StringUtils.hasText(dependency.getGroupId())
                    || !StringUtils.hasText(dependency.getArtifactId())
                    || !StringUtils.hasText(dependency.getVersion())) {
                continue;
            }
            String key = dependency.getGroupId().trim() + ":" + dependency.getArtifactId().trim() + ":" + dependency.getVersion().trim();
            normalized.putIfAbsent(key, DependencyInputDTO.builder()
                    .groupId(dependency.getGroupId().trim())
                    .artifactId(dependency.getArtifactId().trim())
                    .version(dependency.getVersion().trim())
                    .build());
        }

        return normalized.values().stream()
                .map(this::scanDependency)
                .toList();
    }

    @Transactional
    public List<ScanResultDTO.ScanVulnerabilityDTO> searchCatalog(String keyword) {
        String normalized = keyword == null ? "" : keyword.trim();
        if (!StringUtils.hasText(normalized)) {
            return List.of();
        }

        List<ScanResultDTO.ScanVulnerabilityDTO> catalogMatches = dependencyVulnerabilityRepository.searchCatalog(normalized).stream()
                .map(this::toScanVulnerability)
                .toList();
        if (!catalogMatches.isEmpty()) {
            return catalogMatches;
        }

        List<ScanResultDTO.ScanVulnerabilityDTO> persistedMatches = cveVulnerabilityRepository.search(normalized).stream()
                .map(vulnerability -> ScanResultDTO.ScanVulnerabilityDTO.builder()
                        .vulnerabilityId(vulnerability.getId())
                        .cveId(vulnerability.getCveId())
                        .description(vulnerability.getDescription())
                        .severity(vulnerability.getSeverity().name())
                        .cvssScore(vulnerability.getCvssScore())
                        .build())
                .toList();
        if (!persistedMatches.isEmpty()) {
            return persistedMatches;
        }

        return nvdClientService.searchByKeyword(normalized).stream()
                .map(match -> {
                    CVEVulnerability vulnerability = upsertVulnerability(match);
                    return ScanResultDTO.ScanVulnerabilityDTO.builder()
                            .vulnerabilityId(vulnerability.getId())
                            .cveId(vulnerability.getCveId())
                            .description(vulnerability.getDescription())
                            .severity(vulnerability.getSeverity().name())
                            .cvssScore(vulnerability.getCvssScore())
                            .affectedVersionRange(match.getAffectedVersionRange())
                            .safeVersion(match.getSafeVersion())
                            .build();
                })
                .toList();
    }

    private ScanResultDTO scanDependency(DependencyInputDTO input) {
        Dependency dependency = findOrCreateDependency(input);
        List<DependencyVulnerability> matches = dependencyVulnerabilityRepository.findByDependency(dependency);
        if (matches.isEmpty()) {
            matches = enrichFromNvd(dependency);
        }

        List<ScanResultDTO.ScanVulnerabilityDTO> vulnerabilities = matches.stream()
                .map(this::toScanVulnerability)
                .sorted(Comparator.comparing(ScanResultDTO.ScanVulnerabilityDTO::getSeverity).reversed()
                        .thenComparing(ScanResultDTO.ScanVulnerabilityDTO::getCveId))
                .toList();

        return ScanResultDTO.builder()
                .dependencyId(dependency.getId())
                .groupId(dependency.getGroupId())
                .artifactId(dependency.getArtifactId())
                .version(dependency.getVersion())
                .hasVulnerability(!vulnerabilities.isEmpty())
                .vulnerabilities(vulnerabilities)
                .build();
    }

    private Dependency findOrCreateDependency(DependencyInputDTO input) {
        return dependencyRepository.findByGroupIdAndArtifactIdAndVersion(
                        input.getGroupId(), input.getArtifactId(), input.getVersion())
                .orElseGet(() -> dependencyRepository.save(Dependency.builder()
                        .groupId(input.getGroupId())
                        .artifactId(input.getArtifactId())
                        .version(input.getVersion())
                        .build()));
    }

    private List<DependencyVulnerability> enrichFromNvd(Dependency dependency) {
        List<DependencyVulnerability> mappings = new ArrayList<>();
        for (NvdClientService.ExternalVulnerabilityMatch match : nvdClientService.searchByDependency(dependency)) {
            CVEVulnerability vulnerability = upsertVulnerability(match);
            DependencyVulnerability mapping = dependencyVulnerabilityRepository
                    .findByDependencyAndVulnerability(dependency, vulnerability)
                    .orElseGet(() -> dependencyVulnerabilityRepository.save(DependencyVulnerability.builder()
                            .dependency(dependency)
                            .vulnerability(vulnerability)
                            .affectedVersionRange(Optional.ofNullable(match.getAffectedVersionRange()).orElse(dependency.getVersion()))
                            .safeVersion(resolveSafeVersion(dependency, match.getSafeVersion()))
                            .build()));
            if (!StringUtils.hasText(mapping.getSafeVersion())) {
                mapping.setSafeVersion(resolveSafeVersion(dependency, match.getSafeVersion()));
                mapping = dependencyVulnerabilityRepository.save(mapping);
            }
            mappings.add(mapping);
        }
        return mappings;
    }

    private CVEVulnerability upsertVulnerability(NvdClientService.ExternalVulnerabilityMatch match) {
        CVEVulnerability vulnerability = cveVulnerabilityRepository.findByCveId(match.getCveId())
                .orElseGet(CVEVulnerability::new);
        vulnerability.setCveId(match.getCveId());
        vulnerability.setDescription(match.getDescription());
        vulnerability.setSeverity(match.getSeverity());
        vulnerability.setCvssScore(match.getCvssScore());
        vulnerability.setPublishedDate(match.getPublishedDate());
        vulnerability.setLastModified(Optional.ofNullable(match.getLastModified()).orElse(LocalDateTime.now()));
        return cveVulnerabilityRepository.save(vulnerability);
    }

    private String resolveSafeVersion(Dependency dependency, String suggestedSafeVersion) {
        if (StringUtils.hasText(suggestedSafeVersion)) {
            return suggestedSafeVersion;
        }
        return dependencyRepository.findByGroupIdAndArtifactIdOrderByVersionAsc(dependency.getGroupId(), dependency.getArtifactId()).stream()
                .map(Dependency::getVersion)
                .filter(version -> version.compareTo(dependency.getVersion()) > 0)
                .findFirst()
                .orElse(null);
    }

    private ScanResultDTO.ScanVulnerabilityDTO toScanVulnerability(DependencyVulnerability mapping) {
        return ScanResultDTO.ScanVulnerabilityDTO.builder()
                .dependencyId(mapping.getDependency().getId())
                .vulnerabilityId(mapping.getVulnerability().getId())
                .cveId(mapping.getVulnerability().getCveId())
                .description(mapping.getVulnerability().getDescription())
                .severity(mapping.getVulnerability().getSeverity().name())
                .cvssScore(mapping.getVulnerability().getCvssScore())
                .affectedVersionRange(mapping.getAffectedVersionRange())
                .safeVersion(mapping.getSafeVersion())
                .build();
    }
}
