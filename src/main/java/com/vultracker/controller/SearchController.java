package com.vultracker.controller;

import com.vultracker.dto.CVEVulnerabilityDTO;
import com.vultracker.service.NvdClientService;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/search", "/api/v1/search"})
@CrossOrigin(origins = "http://localhost:5173")
public class SearchController {

    private final NvdClientService nvdClientService;

    public SearchController(NvdClientService nvdClientService) {
        this.nvdClientService = nvdClientService;
    }

    @GetMapping
    public List<CVEVulnerabilityDTO> search(@RequestParam("query") String keyword) {
        if (!StringUtils.hasText(keyword) || keyword.length() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search query must be between 1 and 200 characters");
        }
        return nvdClientService.searchCves(keyword.trim());
    }
}
