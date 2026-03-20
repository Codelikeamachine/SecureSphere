package com.vultracker.repository;

import com.vultracker.model.AppUser;
import com.vultracker.model.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByTokenHashAndRevokedFalseAndExpiresAtAfter(String tokenHash, LocalDateTime now);

    long deleteByExpiresAtBefore(LocalDateTime now);

    long countByUserAndRevokedFalseAndExpiresAtAfter(AppUser user, LocalDateTime now);
}

