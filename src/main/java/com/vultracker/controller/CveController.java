package com.vultracker.controller;

import com.vultracker.model.Vulnerability;
import com.vultracker.service.CveService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/cves")
public class CveController {

    private final CveService cveService;

    public CveController(CveService cveService) {
        this.cveService = cveService;
    }

    @GetMapping("/search")
    public List<Vulnerability> searchCves(@RequestParam String keyword) {
        return cveService.searchCves(keyword);
    }
}