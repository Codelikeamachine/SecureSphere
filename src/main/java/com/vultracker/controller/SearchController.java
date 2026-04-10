package com.vultracker.controller;

import com.vultracker.dto.ScanResultDTO;
import com.vultracker.service.PomScannerService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/search", "/api/v1/search"})
@CrossOrigin(origins = "http://localhost:5173")
public class SearchController {

    private final PomScannerService pomScannerService;

    public SearchController(PomScannerService pomScannerService) {
        this.pomScannerService = pomScannerService;
    }

    @GetMapping
    public List<ScanResultDTO> search(@RequestParam("query") String keyword) {
        // This is a simplified implementation
        // In a real application, you would search for vulnerabilities by keyword
        return List.of();
    }
}
