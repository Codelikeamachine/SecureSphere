package com.vultracker.repository;

import com.vultracker.model.ScanHistory;
import com.vultracker.model.AppUser;
import com.vultracker.model.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScanHistoryRepository extends JpaRepository<ScanHistory, Long> {
    Page<ScanHistory> findByUser(AppUser user, Pageable pageable);
    Page<ScanHistory> findByUserAndProject(AppUser user, Project project, Pageable pageable);
    List<ScanHistory> findTop10ByUserOrderByScannedAtDesc(AppUser user);
}

