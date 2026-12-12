package com.securesphere.service;

import com.securesphere.dto.DependencyInputDTO;
import com.securesphere.dto.ScanResultDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class ScanExecutionService {
    private static final Logger log = LoggerFactory.getLogger(ScanExecutionService.class);
    private final VulnerabilityTrackingService tracking;
    private final OsvAdvisoryService osv;

    public ScanExecutionService(VulnerabilityTrackingService tracking, OsvAdvisoryService osv) {
        this.tracking = tracking; this.osv = osv;
    }

    @Async("scanExecutor")
    public void execute(Long scanId, Long projectId, List<DependencyInputDTO> dependencies) {
        try {
            tracking.markRunning(scanId);
            List<ScanResultDTO> results = osv.scanAndStore(projectId, scanId, dependencies);
            tracking.completeScan(scanId, results);
        } catch (Exception e) {
            log.error("Scan {} failed for product {}", scanId, projectId, e);
            tracking.failScan(scanId, e.getMessage());
        }
    }
}
