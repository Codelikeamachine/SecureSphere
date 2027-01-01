package com.securesphere.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "scan_history")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScanHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "total_dependencies", nullable = false)
    private Integer totalDependencies;

    @Column(name = "vulnerable_count", nullable = false)
    private Integer vulnerableCount;

    @Column(name = "scanned_at", nullable = false)
    private LocalDateTime scannedAt;

    @Column(nullable = false, length = 24)
    @Builder.Default
    private String status = "COMPLETED";

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @Lob
    @Column(name = "results_json")
    private String resultsJson;

    @Lob
    @Column(name = "request_json")
    private String requestJson;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "heartbeat_at")
    private LocalDateTime heartbeatAt;

    @PrePersist
    protected void onCreate() {
        scannedAt = LocalDateTime.now();
    }
}
