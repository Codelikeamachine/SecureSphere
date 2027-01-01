package com.securesphere.repository;

import com.securesphere.model.AppUser;
import com.securesphere.model.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    Optional<RefreshToken> findByTokenHashAndRevokedFalseAndExpiresAtAfter(String tokenHash, Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findForRotationByTokenHashAndRevokedFalseAndExpiresAtAfter(String tokenHash, Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findForRotationByTokenHash(String tokenHash);

    long deleteByExpiresAtBefore(Instant now);

    long countByUserAndRevokedFalseAndExpiresAtAfter(AppUser user, Instant now);

    void deleteByUser(AppUser user);
}
