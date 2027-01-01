package com.securesphere.service;

import com.securesphere.model.Vulnerability;
import com.securesphere.repository.VulnerabilityRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class NvdServiceTest {

    private static final String BASE_URL = "https://nvd.example/rest/json/cves/2.0";

    @Test
    void sendsApiKeyAndUpdatesExistingVulnerabilityFromNvdResponse() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(BASE_URL + "?cpeName=cpe:2.3:a:example:widget:1.0:*:*:*:*:*:*:*&resultsPerPage=50"))
                .andExpect(header("apiKey", "nvd-secret"))
                .andRespond(withSuccess("""
                        {"vulnerabilities":[{"cve":{
                          "id":"CVE-2026-1234",
                          "descriptions":[{"lang":"en","value":"Example NVD vulnerability"}],
                          "metrics":{"cvssMetricV31":[{"cvssData":{"baseScore":7.5,"baseSeverity":"HIGH"}}]},
                          "published":"2026-01-01T10:00:00.000Z",
                          "lastModified":"2026-01-02T11:30:00.000Z"
                        }}]}
                        """, MediaType.APPLICATION_JSON));
        Vulnerability existing = new Vulnerability();
        VulnerabilityRepository repository = mock(VulnerabilityRepository.class);
        when(repository.findByCveId("CVE-2026-1234")).thenReturn(Optional.of(existing));
        when(repository.save(any(Vulnerability.class))).thenAnswer(invocation -> invocation.getArgument(0));
        NvdService service = service(builder, repository, "nvd-secret");

        var results = service.fetchVulnerabilities("cpe:2.3:a:example:widget:1.0:*:*:*:*:*:*:*");

        server.verify();
        assertEquals(1, results.size());
        assertSame(existing, results.get(0));
        assertEquals("CVE-2026-1234", existing.getCveId());
        assertEquals("Example NVD vulnerability", existing.getDescription());
        assertEquals("HIGH", existing.getSeverity());
        assertEquals(7.5, existing.getCvssScore());
        assertEquals(LocalDateTime.parse("2026-01-01T10:00:00"), existing.getPublishedDate());
        assertEquals(LocalDateTime.parse("2026-01-02T11:30:00"), existing.getLastModified());
        verify(repository).save(existing);
    }

    @Test
    void handlesMissingOptionalDescriptionAndMetricsWithoutAnApiKey() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(BASE_URL + "?cpeName=vendor:product&resultsPerPage=50"))
                .andRespond(withSuccess("""
                        {"vulnerabilities":[{"cve":{
                          "id":"CVE-2026-5678","descriptions":[],"metrics":{},
                          "published":"2026-02-01T00:00:00Z",
                          "lastModified":"2026-02-02T00:00:00Z"
                        }}]}
                        """, MediaType.APPLICATION_JSON));
        VulnerabilityRepository repository = mock(VulnerabilityRepository.class);
        when(repository.findByCveId("CVE-2026-5678")).thenReturn(Optional.empty());
        when(repository.save(any(Vulnerability.class))).thenAnswer(invocation -> invocation.getArgument(0));
        NvdService service = service(builder, repository, "  ");

        var results = service.fetchVulnerabilities("vendor:product");

        server.verify();
        assertEquals(1, results.size());
        assertEquals("", results.get(0).getDescription());
        assertEquals("UNKNOWN", results.get(0).getSeverity());
        assertEquals(0.0, results.get(0).getCvssScore());
        verify(repository).save(results.get(0));
    }

    @Test
    void mapsNvdUpstreamErrorsToBadGateway() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(BASE_URL + "?cpeName=vendor:product&resultsPerPage=50"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        VulnerabilityRepository repository = mock(VulnerabilityRepository.class);
        NvdService service = service(builder, repository, "");

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.fetchVulnerabilities("vendor:product"));

        server.verify();
        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
        verify(repository, never()).save(any());
    }

    private static NvdService service(RestClient.Builder builder, VulnerabilityRepository repository, String apiKey) {
        NvdService service = new NvdService(builder.build(), new ObjectMapper(), repository);
        ReflectionTestUtils.setField(service, "nvdBaseUrl", BASE_URL);
        ReflectionTestUtils.setField(service, "apiKey", apiKey);
        ReflectionTestUtils.setField(service, "resultsPerPage", 50);
        return service;
    }
}
