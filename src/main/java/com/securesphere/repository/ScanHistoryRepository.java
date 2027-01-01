package com.securesphere.repository;

import com.securesphere.model.ScanHistory;
import com.securesphere.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Collection;

@Repository
public interface ScanHistoryRepository extends JpaRepository<ScanHistory, Long> {
    List<ScanHistory> findByUserOrderByScannedAtDesc(AppUser user);

    List<ScanHistory> findByUserAndProjectIdInOrderByScannedAtDesc(AppUser user, List<Long> projectIds);
    List<ScanHistory> findByProjectIdInOrderByScannedAtDesc(List<Long> projectIds);
    boolean existsByProjectIdAndStatusIn(Long projectId, Collection<String> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<ScanHistory> findByStatusOrderByScannedAtAsc(String status, Pageable pageable);

    @Modifying
    @Query("update ScanHistory s set s.status = 'QUEUED', s.startedAt = null, s.heartbeatAt = null " +
            "where s.status = 'RUNNING' and s.heartbeatAt < :expiredBefore")
    int requeueExpiredLeases(@Param("expiredBefore") java.time.LocalDateTime expiredBefore);
}
