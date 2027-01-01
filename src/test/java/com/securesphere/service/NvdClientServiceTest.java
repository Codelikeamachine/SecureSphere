package com.securesphere.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class NvdClientServiceTest {
    private static final String BASE = "https://nvd.example/rest/json/cves/2.0";

    @Test
    void searchesAndPrefersNewestCvssMetricWhileSkippingEmptyIds() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(BASE + "?keywordSearch=openssl&resultsPerPage=20"))
                .andExpect(header("apiKey", "test-key"))
                .andRespond(withSuccess("""
                        {"vulnerabilities":[
                          {"cve":{"id":"CVE-2026-0001","descriptions":[{"lang":"fr","value":"français"},{"lang":"en","value":"English advisory"}],
                            "published":"2026-01-01T00:00:00Z","lastModified":"2026-01-02T00:00:00Z",
                            "metrics":{"cvssMetricV40":[{"cvssData":{"baseScore":9.8,"baseSeverity":"CRITICAL"}}],
                              "cvssMetricV31":[{"cvssData":{"baseScore":1.0,"baseSeverity":"LOW"}}]}}},
                          {"cve":{"id":"","descriptions":[]}},
                          {"cve":{"id":"CVE-2026-0002","descriptions":[{"lang":"fr","value":"Sans anglais"}],
                            "metrics":{"cvssMetricV31":[{"cvssData":{"baseScore":0}}]}}},
                          {"cve":{"id":"CVE-2026-0003","metrics":{}}}
                        ]}
                        """, MediaType.APPLICATION_JSON));
        NvdClientService service = new NvdClientService(builder.build(), new ObjectMapper(), BASE, "test-key", 20);

        var results = service.searchCves("openssl");

        server.verify();
        assertEquals(3, results.size());
        assertEquals("English advisory", results.get(0).getDescription());
        assertEquals(9.8, results.get(0).getCvssScore());
        assertEquals("CRITICAL", results.get(0).getSeverity());
        assertEquals("2026-01-01T00:00:00Z", results.get(0).getPublished());
        assertEquals("", results.get(1).getDescription());
        assertEquals(0.0, results.get(1).getCvssScore());
        assertEquals("NONE", results.get(1).getSeverity());
        assertNull(results.get(2).getCvssScore());
        assertEquals("UNKNOWN", results.get(2).getSeverity());
    }

    @Test
    void clampsPageSizeAndOmitsBlankApiKey() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(BASE + "?keywordSearch=react&resultsPerPage=1"))
                .andExpect(headerDoesNotExist("apiKey"))
                .andRespond(withSuccess("{\"vulnerabilities\":[]}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "?keywordSearch=react&resultsPerPage=100"))
                .andRespond(withSuccess("{\"vulnerabilities\":[]}", MediaType.APPLICATION_JSON));

        assertTrue(new NvdClientService(builder.build(), new ObjectMapper(), BASE, " ", 0)
                .searchCves("react").isEmpty());
        assertTrue(new NvdClientService(builder.build(), new ObjectMapper(), BASE, "", 200)
                .searchCves("react").isEmpty());
        server.verify();
    }

    @Test
    void mapsNvdTransportFailuresToGatewayErrors() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(BASE + "?keywordSearch=openssl&resultsPerPage=20"))
                .andRespond(withServerError());
        NvdClientService service = new NvdClientService(builder.build(), new ObjectMapper(), BASE, "", 20);

        var error = assertThrows(ResponseStatusException.class, () -> service.searchCves("openssl"));

        assertEquals(502, error.getStatusCode().value());
    }
}
