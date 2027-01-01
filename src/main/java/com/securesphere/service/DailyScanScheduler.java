package com.securesphere.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("!test")
public class DailyScanScheduler {
    private static final Logger log = LoggerFactory.getLogger(DailyScanScheduler.class);
    private final ScheduledScanService scanService;

    public DailyScanScheduler(ScheduledScanService scanService) {
        this.scanService = scanService;
    }

    @Scheduled(cron = "${app.scan.daily-cron:0 0 2 * * *}", zone = "UTC")
    public void runDailyScans() {
        for (Long projectId : scanService.projectIds()) {
            try {
                scanService.queueDailyScan(projectId);
            } catch (Exception e) {
                log.error("Could not queue scheduled scan for product {}", projectId, e);
            }
        }
    }
}
