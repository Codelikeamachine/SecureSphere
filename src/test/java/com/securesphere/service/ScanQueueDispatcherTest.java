package com.securesphere.service;

import com.securesphere.dto.DependencyInputDTO;
import com.securesphere.service.VulnerabilityTrackingService.QueuedScan;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.TaskRejectedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

class ScanQueueDispatcherTest {
    private VulnerabilityTrackingService tracking;
    private ScanExecutionService execution;
    private ScanQueueDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        tracking = mock(VulnerabilityTrackingService.class);
        execution = mock(ScanExecutionService.class);
        dispatcher = new ScanQueueDispatcher(tracking, execution, 900, 4);
    }

    @Test
    void stopsPollingWhenNoQueuedScanCanBeClaimed() {
        when(tracking.claimNextScan()).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> dispatcher.dispatchOne());

        verify(tracking).claimNextScan();
        verify(execution, never()).execute(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void dispatchesClaimedScan() {
        List<DependencyInputDTO> dependencies = List.of(DependencyInputDTO.builder()
                .groupId("npm").artifactId("example").version("1.0.0").build());
        when(tracking.claimNextScan()).thenReturn(Optional.of(new QueuedScan(10L, 20L, dependencies)), Optional.empty());

        dispatcher.dispatchOne();

        verify(execution).execute(10L, 20L, dependencies);
        verify(tracking, org.mockito.Mockito.times(2)).claimNextScan();
    }

    @Test
    void releasesClaimWhenWorkerPoolRejectsTask() {
        when(tracking.claimNextScan()).thenReturn(Optional.of(new QueuedScan(10L, 20L, List.of())));
        doThrow(new TaskRejectedException("worker pool is full"))
                .when(execution).execute(10L, 20L, List.of());

        dispatcher.dispatchOne();

        verify(tracking).releaseQueuedScan(10L);
        verify(tracking).claimNextScan();
        verify(tracking, never()).failScan(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void marksClaimFailedWhenDispatchThrowsUnexpectedly() {
        when(tracking.claimNextScan()).thenReturn(Optional.of(new QueuedScan(10L, 20L, List.of())), Optional.empty());
        doThrow(new IllegalStateException("dispatch failed"))
                .when(execution).execute(10L, 20L, List.of());

        dispatcher.dispatchOne();

        verify(tracking).failScan(10L, "dispatch failed");
        verify(tracking, org.mockito.Mockito.times(2)).claimNextScan();
    }

    @Test
    void requeuesExpiredWorkerLeases() {
        when(tracking.requeueExpiredScans(900)).thenReturn(2);

        dispatcher.recoverExpiredLeases();

        verify(tracking).requeueExpiredScans(900);
    }
}
