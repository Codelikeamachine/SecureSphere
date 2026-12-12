package com.vultracker.repository;

import com.vultracker.model.ScanHistory;
import com.vultracker.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScanHistoryRepository extends JpaRepository<ScanHistory, Long> {
    List<ScanHistory> findByUserOrderByScannedAtDesc(AppUser user);

    List<ScanHistory> findByUserAndProjectIdInOrderByScannedAtDesc(AppUser user, List<Long> projectIds);
}
