package com.securesphere.service;

import com.securesphere.dto.DependencyInputDTO;
import com.securesphere.exception.ResourceNotFoundException;
import com.securesphere.model.Project;
import com.securesphere.repository.OrganizationMembershipRepository;
import com.securesphere.repository.ProjectRepository;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ScheduledScanService {
    private final ProjectRepository projects;
    private final OrganizationMembershipRepository memberships;
    private final VulnerabilityTrackingService tracking;
    private final ScanExecutionService executor;

    public ScheduledScanService(ProjectRepository projects,
                                        OrganizationMembershipRepository memberships,
                                        VulnerabilityTrackingService tracking,
                                        ScanExecutionService executor) {
        this.projects = projects;
        this.memberships = memberships;
        this.tracking = tracking;
        this.executor = executor;
    }

    @Transactional(readOnly = true)
    public List<Long> projectIds() {
        return projects.findAllProjectIds();
    }

    @Transactional
    public boolean queueDailyScan(Long projectId) {
        Project project = projects.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        if (project.getDependencies().isEmpty()) return false;
        var ownerMembership = memberships.findFirstByOrganizationIdOrderByCreatedAtAsc(project.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Organization has no members"));
        List<DependencyInputDTO> inventory = project.getDependencies().stream()
                .map(dependency -> DependencyInputDTO.builder()
                        .groupId(dependency.getGroupId())
                        .artifactId(dependency.getArtifactId())
                        .version(dependency.getVersion())
                        .build())
                .toList();
        var scan = tracking.queueScan(ownerMembership.getUser(), projectId);
        try {
            executor.execute(scan.getId(), projectId, inventory);
            return true;
        } catch (TaskRejectedException e) {
            tracking.failScan(scan.getId(), "Scan queue is full. Scheduled scan will be retried on the next run.");
            return false;
        }
    }
}
