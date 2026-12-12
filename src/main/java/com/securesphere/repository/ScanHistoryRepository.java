package com.securesphere.repository;

import com.securesphere.model.ScanHistory;
import com.securesphere.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Collection;

@Repository
public interface ScanHistoryRepository extends JpaRepository<ScanHistory, Long> {
    List<ScanHistory> findByUserOrderByScannedAtDesc(AppUser user);

    List<ScanHistory> findByUserAndProjectIdInOrderByScannedAtDesc(AppUser user, List<Long> projectIds);
    List<ScanHistory> findByProjectIdInOrderByScannedAtDesc(List<Long> projectIds);
    boolean existsByProjectIdAndStatusIn(Long projectId, Collection<String> statuses);
}
