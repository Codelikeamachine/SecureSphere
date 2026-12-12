package com.vultracker.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vultracker.dto.CVEVulnerabilityDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

@Service
public class NvdClientService {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final String baseUrl;
    private final String apiKey;
    private final int resultsPerPage;

    public NvdClientService(
            RestTemplate restTemplate,
            ObjectMapper objectMapper,
            @Value("${app.nvd.base-url}") String baseUrl,
            @Value("${app.nvd.api-key:}") String apiKey,
            @Value("${app.nvd.results-per-page:20}") int resultsPerPage
    ) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.resultsPerPage = Math.min(Math.max(resultsPerPage, 1), 100);
    }

    public List<CVEVulnerabilityDTO> searchCves(String keyword) {
        URI uri = UriComponentsBuilder.fromUriString(baseUrl)
                .queryParam("keywordSearch", keyword)
                .queryParam("resultsPerPage", resultsPerPage)
                .build()
                .encode()
                .toUri();

        HttpHeaders headers = new HttpHeaders();
        if (StringUtils.hasText(apiKey)) {
            headers.set("apiKey", apiKey);
        }

        try {
            ResponseEntity<String> response = restTemplate.exchange(
                    uri,
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    String.class
            );
            return parseResults(response.getBody());
        } catch (RestClientException | JsonProcessingException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "NVD vulnerability search is temporarily unavailable",
                    exception
            );
        }
    }

    private List<CVEVulnerabilityDTO> parseResults(String responseBody) throws JsonProcessingException {
        JsonNode vulnerabilities = objectMapper.readTree(responseBody).path("vulnerabilities");
        List<CVEVulnerabilityDTO> results = new ArrayList<>();
        for (JsonNode item : vulnerabilities) {
            JsonNode cve = item.path("cve");
            String id = cve.path("id").asText("");
            if (id.isBlank()) {
                continue;
            }

            CVEVulnerabilityDTO result = new CVEVulnerabilityDTO();
            result.setCveId(id);
            result.setDescription(findEnglishDescription(cve.path("descriptions")));
            result.setPublished(cve.path("published").asText(null));
            result.setLastModified(cve.path("lastModified").asText(null));
            result.setCvssScore(findCvssScore(cve.path("metrics")));
            result.setSeverity(findSeverity(cve.path("metrics"), result.getCvssScore()));
            results.add(result);
        }
        return results;
    }

    private String findEnglishDescription(JsonNode descriptions) {
        for (JsonNode description : descriptions) {
            if ("en".equals(description.path("lang").asText())) {
                return description.path("value").asText("");
            }
        }
        return "";
    }

    private Double findCvssScore(JsonNode metrics) {
        for (String metricName : List.of("cvssMetricV40", "cvssMetricV31", "cvssMetricV30", "cvssMetricV2")) {
            JsonNode metric = metrics.path(metricName).path(0).path("cvssData");
            if (metric.path("baseScore").isNumber()) {
                return metric.path("baseScore").asDouble();
            }
        }
        return null;
    }

    private String findSeverity(JsonNode metrics, Double score) {
        for (String metricName : List.of("cvssMetricV40", "cvssMetricV31", "cvssMetricV30", "cvssMetricV2")) {
            String severity = metrics.path(metricName).path(0).path("cvssData").path("baseSeverity").asText("");
            if (!severity.isBlank()) {
                return severity;
            }
        }
        if (score == null) {
            return "UNKNOWN";
        }
        if (score >= 9.0) return "CRITICAL";
        if (score >= 7.0) return "HIGH";
        if (score >= 4.0) return "MEDIUM";
        if (score > 0) return "LOW";
        return "NONE";
    }
}
