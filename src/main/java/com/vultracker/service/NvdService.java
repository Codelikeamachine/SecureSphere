package com.vultracker.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vultracker.model.Vulnerability;
import com.vultracker.repository.VulnerabilityRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
public class NvdService {

    @Value("${app.nvd.base-url}")
    private String nvdBaseUrl;

    @Value("${app.nvd.api-key}")
    private String apiKey;

    @Value("${app.nvd.results-per-page}")
    private int resultsPerPage;

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final VulnerabilityRepository vulnerabilityRepository;

    public NvdService(RestTemplate restTemplate, ObjectMapper objectMapper, VulnerabilityRepository vulnerabilityRepository) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
        this.vulnerabilityRepository = vulnerabilityRepository;
    }

    public List<Vulnerability> fetchVulnerabilities(String cpeName) {
        List<Vulnerability> vulnerabilities = new ArrayList<>();
        String url = nvdBaseUrl + "?cpeName=" + cpeName + "&resultsPerPage=" + resultsPerPage;
        if (apiKey != null && !apiKey.isEmpty()) {
            // Add api key if available
        }

        try {
            ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);
            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode vulnerabilitiesNode = root.path("vulnerabilities");

            for (JsonNode vulnNode : vulnerabilitiesNode) {
                JsonNode cve = vulnNode.path("cve");
                String cveId = cve.path("id").asText();
                String description = cve.path("descriptions").get(0).path("value").asText();
                JsonNode metrics = cve.path("metrics");
                double cvssScore = 0.0;
                String severity = "UNKNOWN";
                if (metrics.has("cvssMetricV31")) {
                    JsonNode cvss = metrics.path("cvssMetricV31").get(0).path("cvssData");
                    cvssScore = cvss.path("baseScore").asDouble();
                    severity = cvss.path("baseSeverity").asText();
                }
                LocalDateTime publishedDate = LocalDateTime.parse(cve.path("published").asText(), DateTimeFormatter.ISO_DATE_TIME);
                LocalDateTime lastModified = LocalDateTime.parse(cve.path("lastModified").asText(), DateTimeFormatter.ISO_DATE_TIME);

                Vulnerability vulnerability = vulnerabilityRepository.findByCveId(cveId).orElse(new Vulnerability());
                vulnerability.setCveId(cveId);
                vulnerability.setDescription(description);
                vulnerability.setSeverity(severity);
                vulnerability.setCvssScore(cvssScore);
                vulnerability.setPublishedDate(publishedDate);
                vulnerability.setLastModified(lastModified);
                vulnerabilityRepository.save(vulnerability);
                vulnerabilities.add(vulnerability);
            }
        } catch (Exception e) {
            // Handle error
        }
        return vulnerabilities;
    }
}
