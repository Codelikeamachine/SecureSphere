package com.securesphere.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.securesphere.model.Vulnerability;
import com.securesphere.repository.VulnerabilityRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.util.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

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

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final VulnerabilityRepository vulnerabilityRepository;

    public NvdService(RestClient restClient, ObjectMapper objectMapper, VulnerabilityRepository vulnerabilityRepository) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.vulnerabilityRepository = vulnerabilityRepository;
    }

    public List<Vulnerability> fetchVulnerabilities(String cpeName) {
        List<Vulnerability> vulnerabilities = new ArrayList<>();
        String url = nvdBaseUrl + "?cpeName=" + cpeName + "&resultsPerPage=" + resultsPerPage;

        try {
            ResponseEntity<String> response = restClient.get().uri(url)
                    .headers(headers -> {
                        if (StringUtils.hasText(apiKey)) headers.set("apiKey", apiKey);
                    })
                    .retrieve().toEntity(String.class);
            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode vulnerabilitiesNode = root.path("vulnerabilities");

            for (JsonNode vulnNode : vulnerabilitiesNode) {
                JsonNode cve = vulnNode.path("cve");
                String cveId = cve.path("id").asText();
                String description = cve.path("descriptions").path(0).path("value").asText("");
                JsonNode metrics = cve.path("metrics");
                double cvssScore = 0.0;
                String severity = "UNKNOWN";
                JsonNode cvss = metrics.path("cvssMetricV31").path(0).path("cvssData");
                if (!cvss.isMissingNode()) {
                    cvssScore = cvss.path("baseScore").asDouble();
                    severity = cvss.path("baseSeverity").asText("UNKNOWN");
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
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "NVD vulnerability lookup is temporarily unavailable", e);
        }
        return vulnerabilities;
    }
}
