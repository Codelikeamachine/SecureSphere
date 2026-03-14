package com.vultracker.service;

import com.vultracker.model.Vulnerability;
import com.vultracker.repository.VulnerabilityRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;
import reactor.core.publisher.Mono;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class CveService {

    private final WebClient webClient;
    private final VulnerabilityRepository vulnerabilityRepository;

    public CveService(VulnerabilityRepository vulnerabilityRepository) {
        ConnectionProvider provider = ConnectionProvider.builder("custom")
                .maxConnections(50)
                .build();

        HttpClient httpClient = HttpClient.create(provider)
                .responseTimeout(java.time.Duration.ofSeconds(60));

        this.webClient = WebClient.builder()
                .baseUrl("https://services.nvd.nist.gov/rest/json/cves/2.0")
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(16 * 1024 * 1024))
                .build();
        this.vulnerabilityRepository = vulnerabilityRepository;
    }

    public List<Vulnerability> searchCves(String keyword) {
        String uri = "?keywordSearch=" + keyword;

        Map<String, Object> response = webClient.get()
                .uri(uri)
                .retrieve()
                .bodyToMono(Map.class)
                .onErrorResume(e -> {
                    System.err.println("Error fetching CVEs: " + e.getMessage());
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
                } catch (Exception ignored) {}

                Vulnerability v = Vulnerability.builder()
                        .cveId(cveId)
                        .Title(cveId)
                        .Description(description)
                        .Severity("Unknown")
                        .status("Unverified")
                        .source("NVD")
                        .createdAt(LocalDateTime.now())
                        .updatedAt(LocalDateTime.now())
                        .build();

                saved.add(vulnerabilityRepository.save(v));
            }
        }

        return saved;
    }
}