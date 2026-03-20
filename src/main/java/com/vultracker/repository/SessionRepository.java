package com.vultracker.repository;

import com.vultracker.model.Session;
import com.vultracker.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.List;

@Repository
public interface SessionRepository extends JpaRepository<Session, Long> {
    @Query("SELECT s FROM Session s LEFT JOIN FETCH s.user WHERE s.sessionToken = :token")
    Optional<Session> findBySessionToken(@Param("token") String sessionToken);
    
    List<Session> findAllByUserAndIsActiveTrue(AppUser user);
    void deleteByExpiresAtBefore(LocalDateTime dateTime);
    long countByUserAndIsActiveTrue(AppUser user);
}

