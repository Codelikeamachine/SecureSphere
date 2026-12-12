package com.securesphere.service;

import com.securesphere.dto.DependencyInputDTO;
import com.securesphere.dto.ScanResultDTO;
import com.securesphere.model.AppUser;
import com.securesphere.model.Dependency;
import com.securesphere.model.Project;
import com.securesphere.repository.AppUserRepository;
import com.securesphere.repository.ProjectRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Component
@Profile("!test")
public class DailyScanScheduler {
    private static final Logger log = LoggerFactory.getLogger(DailyScanScheduler.class);
    private final ProjectRepository projects;
    private final AppUserRepository users;
    private final OsvAdvisoryService osv;
    private final VulnerabilityTrackingService tracking;

    public DailyScanScheduler(ProjectRepository projects, AppUserRepository users,
                              OsvAdvisoryService osv, VulnerabilityTrackingService tracking) {
        this.projects = projects; this.users = users; this.osv = osv; this.tracking = tracking;
    }

    @Scheduled(cron = "${app.scan.daily-cron:0 0 2 * * *}", zone = "UTC")
    @Transactional
    public void runDailyScans() {
        for (Long projectId : projects.findAll().stream().map(Project::getId).toList()) {
            try { scanProject(projectId); }
            catch (Exception e) { log.error("Scheduled scan failed for product {}", projectId, e); }
        }
    }

    private void scanProject(Long projectId) {
        Project project = projects.findById(projectId).orElse(null);
        if (project == null || project.getDependencies().isEmpty()) return;
        List<DependencyInputDTO> inventory = project.getDependencies().stream()
                .map(this::toInput).toList();
        List<ScanResultDTO> results = osv.scanAndStore(projectId, null, inventory);
        AppUser actor = project.getUsers().stream().findFirst()
                .flatMap(u -> users.findById(u.getId())).orElse(null);
        if (actor != null) {
            int vulnerable = (int) results.stream().filter(ScanResultDTO::isHasVulnerability).count();
            tracking.recordScan(actor, projectId, results.size(), vulnerable);
        }
    }

    private DependencyInputDTO toInput(Dependency dependency) {
        return DependencyInputDTO.builder().groupId(dependency.getGroupId())
                .artifactId(dependency.getArtifactId()).version(dependency.getVersion()).build();
    }
}
