package com.vultracker.service;

import com.vultracker.model.Vulnerability;
import com.vultracker.repository.VulnerabilityRepository;
import com.vultracker.util.Constants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;
import reactor.core.publisher.Mono;
import java.time.LocalDateTime;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class CveService {

    private static final Logger logger = LoggerFactory.getLogger(CveService.class);
    private final WebClient webClient;
    private final VulnerabilityRepository vulnerabilityRepository;

    public CveService(VulnerabilityRepository vulnerabilityRepository) {
        ConnectionProvider provider = ConnectionProvider.builder("custom")
                .maxConnections(Constants.MAX_CONNECTIONS)
                .build();

        HttpClient httpClient = HttpClient.create(provider)
                .responseTimeout(Duration.ofSeconds(Constants.CONNECTION_TIMEOUT_SECONDS));

        this.webClient = WebClient.builder()
                .baseUrl(Constants.NVD_API_BASE_URL)
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(Constants.MAX_IN_MEMORY_SIZE))
                .build();
        this.vulnerabilityRepository = vulnerabilityRepository;
    }

    public List<Vulnerability> searchCves(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            logger.warn("CVE search attempted with empty keyword");
            return new ArrayList<>();
        }

        logger.info("Searching CVEs with keyword: {}", keyword);
        String uri = "?keywordSearch=" + keyword;

        Map<String, Object> response = webClient.get()
                .uri(uri)
                .retrieve()
                .bodyToMono(Map.class)
                .onErrorResume(e -> {
                    logger.error(Constants.ERROR_FETCHING_CVES + e.getMessage(), e);
                    return Mono.just(Map.of());
                })
                .block();

        List<Map<String, Object>> cveItems =
                (List<Map<String, Object>>) response.getOrDefault("vulnerabilities", List.of());

        List<Vulnerability> saved = new ArrayList<>();

        for (Map<String, Object> cve : cveItems) {
            Map<String, Object> cveData = (Map<String, Object>) cve.get("cve");
            String cveId = (String) cveData.get("id");

            if (vulnerabilityRepository.findAll().stream()
                    .noneMatch(v -> cveId.equals(v.getCveId()))) {

                String description = "";
                try {
                    Map<String, Object> descObj = (Map<String, Object>) ((List<?>) ((Map<?, ?>) cveData.get("descriptions")).get("description_data")).get(0);
                    description = (String) descObj.get("value");
                } catch (Exception ignored) {
                    logger.debug("Could not extract description for CVE: {}", cveId);
                }

                Vulnerability v = Vulnerability.builder()
                        .cveId(cveId)
                        .title(cveId)
                        .description(description)
                        .severity(Constants.SEVERITY_UNKNOWN)
                        .status(Constants.STATUS_UNVERIFIED)
                        .source(Constants.SOURCE_NVD)
                        .createdAt(LocalDateTime.now())
                        .updatedAt(LocalDateTime.now())
                        .build();

                saved.add(vulnerabilityRepository.save(v));
                logger.info("Saved new CVE: {}", cveId);
            }
        }

        logger.info("Found and saved {} new CVEs for keyword: {}", saved.size(), keyword);
        return saved;
    }
}