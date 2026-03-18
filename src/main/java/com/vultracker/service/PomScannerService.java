package com.vultracker.service;

import com.vultracker.dto.ScanResultDTO;
import com.vultracker.dto.VulnerabilityDetailDTO;
import com.vultracker.model.Vulnerability;
import com.vultracker.repository.VulnerabilityRepository;
import org.dom4j.Document;
import org.dom4j.DocumentException;
import org.dom4j.Element;
import org.dom4j.io.SAXReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class PomScannerService {

    private static final Logger logger = LoggerFactory.getLogger(PomScannerService.class);
    private final VulnerabilityRepository vulnerabilityRepository;

    public PomScannerService(VulnerabilityRepository vulnerabilityRepository) {
        this.vulnerabilityRepository = vulnerabilityRepository;
    }

    public static class Dependency {
        public String groupId;
        public String artifactId;
        public String version;

        public Dependency(String groupId, String artifactId, String version) {
            this.groupId = groupId;
            this.artifactId = artifactId;
            this.version = version;
        }

        @Override
        public String toString() {
            return groupId + ":" + artifactId + ":" + version;
        }
    }

    /**
     * Extracts dependencies from a POM XML file
     * @param pomXmlStream InputStream of pom.xml file
     * @return List of extracted dependencies
     * @throws DocumentException if XML parsing fails
     */
    public List<Dependency> extractDependencies(InputStream pomXmlStream) throws DocumentException {
        List<Dependency> dependencies = new ArrayList<>();

        SAXReader reader = new SAXReader();
        Document document = reader.read(pomXmlStream);
        Element root = document.getRootElement();

        Element depsElement = root.element("dependencies");
        if (depsElement != null) {
            for (Element dep : depsElement.elements("dependency")) {
                String groupId = dep.elementText("groupId");
                String artifactId = dep.elementText("artifactId");
                String version = dep.elementText("version");
                if (groupId != null && artifactId != null && version != null) {
                    dependencies.add(new Dependency(groupId, artifactId, version));
                }
            }
        }

        logger.info("Extracted {} dependencies from POM file", dependencies.size());
        return dependencies;
    }

    /**
     * Checks each dependency for existing vulnerabilities in the database
     * Optimized to avoid N+1 queries: loads all vulnerabilities once, then filters in-memory
     * 
     * @param dependencies List of dependencies to check
     * @return List of scan results showing vulnerabilities found
     */
    public List<ScanResultDTO> checkDependenciesForVulnerabilities(List<Dependency> dependencies) {
        List<ScanResultDTO> results = new ArrayList<>();

        // Load ALL vulnerabilities ONCE with EntityGraph to avoid N+1 query problem
        List<Vulnerability> allVulnerabilities = vulnerabilityRepository.findAll();
        logger.debug("Loaded {} vulnerabilities from database for dependency checking", allVulnerabilities.size());

        for (Dependency dep : dependencies) {
            String searchKeyword = dep.artifactId.toLowerCase();
            String dependencyKey = dep.groupId + ":" + dep.artifactId;
            
            // Filter vulnerabilities in-memory (no additional DB queries)
            List<Vulnerability> relatedVulnerabilities = allVulnerabilities.stream()
                    .filter(v -> {
                        boolean titleMatch = v.getTitle() != null && v.getTitle().toLowerCase().contains(searchKeyword);
                        boolean descMatch = v.getDescription() != null && v.getDescription().toLowerCase().contains(searchKeyword);
                        boolean depNameMatch = v.getDependencyName() != null && v.getDependencyName().equalsIgnoreCase(dependencyKey);
                        return titleMatch || descMatch || depNameMatch;
                    })
                    .collect(Collectors.toList());

            boolean hasVulnerability = !relatedVulnerabilities.isEmpty();

            List<VulnerabilityDetailDTO> vulnDetails = relatedVulnerabilities.stream()
                    .map(this::mapToVulnerabilityDetailDTO)
                    .collect(Collectors.toList());

            ScanResultDTO result = ScanResultDTO.builder()
                    .groupId(dep.groupId)
                    .artifactId(dep.artifactId)
                    .version(dep.version)
                    .hasVulnerability(hasVulnerability)
                    .vulnerabilities(vulnDetails)
                    .build();

            results.add(result);
            
            if (hasVulnerability) {
                logger.info("Found {} vulnerabilities for: {} v{}", vulnDetails.size(), dep.artifactId, dep.version);
            }
        }

        return results;
    }

    /**
     * Maps Vulnerability entity to VulnerabilityDetailDTO with all related data
     * @param vuln Vulnerability entity
     * @return VulnerabilityDetailDTO with formatted data
     */
    private VulnerabilityDetailDTO mapToVulnerabilityDetailDTO(Vulnerability vuln) {
        List<String> affectedVersions = vuln.getAffectedVersions() != null
                ? vuln.getAffectedVersions().stream()
                .map(av -> av.getVersionString())
                .collect(Collectors.toList())
                : new ArrayList<>();

        List<String> safeVersions = vuln.getSafeVersions() != null
                ? vuln.getSafeVersions().stream()
                .map(sv -> sv.getVersionString())
                .collect(Collectors.toList())
                : new ArrayList<>();

        return VulnerabilityDetailDTO.builder()
                .id(vuln.getId())
                .cveId(vuln.getCveId())
                .title(vuln.getTitle())
                .description(vuln.getDescription())
                .severity(vuln.getSeverity())
                .status(vuln.getStatus())
                .affectedVersions(affectedVersions)
                .safeVersions(safeVersions)
                .cvssScore(vuln.getCvssScore())
                .cvssVector(vuln.getCvssVector())
                .dependencyName(vuln.getDependencyName())
                .vulnerableVersion(vuln.getVulnerableVersion())
                .recommendedVersion(vuln.getRecommendedVersion())
                .detectedDate(vuln.getCreatedAt())
                .fixedDate(vuln.getFixedDate())
                .source(vuln.getSource())
                .build();
    }
}

