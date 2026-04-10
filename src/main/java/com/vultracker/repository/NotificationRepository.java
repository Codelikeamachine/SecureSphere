package com.vultracker.repository;

import com.vultracker.model.AppUser;
import com.vultracker.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findTop20ByUserOrderByCreatedAtDesc(AppUser user);

    Optional<Notification> findByIdAndUser(Long id, AppUser user);
}
