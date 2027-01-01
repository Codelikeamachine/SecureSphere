package com.securesphere.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;

@Component
@Profile("!test")
public class ScanQueueDispatcher {
    private static final Logger log = LoggerFactory.getLogger(ScanQueueDispatcher.class);
    private final VulnerabilityTrackingService tracking;
    private final ScanExecutionService execution;
    private final long leaseSeconds;
    private final int dispatchBatchSize;

    public ScanQueueDispatcher(VulnerabilityTrackingService tracking, ScanExecutionService execution,
                               @Value("${app.scan.worker-lease-seconds:900}") long leaseSeconds,
                               @Value("${app.scan.dispatch-batch-size:4}") int dispatchBatchSize) {
        this.tracking = tracking;
        this.execution = execution;
        this.leaseSeconds = leaseSeconds;
        this.dispatchBatchSize = Math.max(1, dispatchBatchSize);
    }

    @Scheduled(fixedDelayString = "${app.scan.poll-delay-ms:1000}")
    public void dispatchOne() {
        for (int index = 0; index < dispatchBatchSize; index++) {
            var claimed = tracking.claimNextScan();
            if (claimed.isEmpty()) return;
            var scan = claimed.get();
            try {
                execution.execute(scan.scanId(), scan.projectId(), scan.dependencies());
            } catch (TaskRejectedException e) {
                tracking.releaseQueuedScan(scan.scanId());
                log.warn("Scan {} remains queued because the worker pool is full", scan.scanId());
                return;
            } catch (Exception e) {
                tracking.failScan(scan.scanId(), e.getMessage());
                log.error("Could not dispatch scan {}", scan.scanId(), e);
            }
        }
    }

    @Scheduled(fixedDelayString = "${app.scan.recovery-delay-ms:30000}")
    public void recoverExpiredLeases() {
        int recovered = tracking.requeueExpiredScans(leaseSeconds);
        if (recovered > 0) log.warn("Requeued {} scan(s) whose worker lease expired", recovered);
    }
}
