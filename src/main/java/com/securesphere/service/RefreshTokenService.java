package com.securesphere.service;

import com.securesphere.exception.AuthenticationException;
import com.securesphere.model.RefreshToken;
import com.securesphere.model.AppUser;
import com.securesphere.repository.AppUserRepository;
import com.securesphere.repository.RefreshTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

@Service
public class RefreshTokenService {

    @Value("${app.auth.refresh-token-ttl-hours:168}")
    private long refreshTokenTtlHours;

    private final RefreshTokenRepository refreshTokenRepository;
    private final AppUserRepository appUserRepository;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, AppUserRepository appUserRepository) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.appUserRepository = appUserRepository;
    }

    public Optional<RefreshToken> findByToken(String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        Optional<RefreshToken> hashed = refreshTokenRepository.findByTokenHashAndRevokedFalseAndExpiresAtAfter(hash(token), Instant.now());
        if (hashed.isPresent()) return hashed;
        // Upgrade existing UUID refresh tokens in place so deployed sessions survive this change.
        return refreshTokenRepository.findByTokenHash(token)
                .filter(t -> !Boolean.TRUE.equals(t.getRevoked()) && t.getExpiresAt().isAfter(Instant.now()))
                .map(t -> { t.setTokenHash(hash(token)); return refreshTokenRepository.save(t); });
    }

    public String createRefreshToken(Long userId) {
        byte[] tokenBytes = new byte[32];
        new SecureRandom().nextBytes(tokenBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(appUserRepository.findById(userId).orElseThrow());
        refreshToken.setTokenHash(hash(rawToken));
        refreshToken.setExpiresAt(Instant.now().plusSeconds(refreshTokenTtlHours * 3600));
        refreshToken.setRevoked(false);
        refreshToken.setCreatedAt(Instant.now());
        refreshTokenRepository.save(refreshToken);
        return rawToken;
    }

    private String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    public RefreshToken verifyExpiration(RefreshToken token) {
        if (Boolean.TRUE.equals(token.getRevoked()) || token.getExpiresAt().isBefore(Instant.now())) {
            refreshTokenRepository.delete(token);
            throw new AuthenticationException("Refresh token was expired. Please sign in again");
        }
        return token;
    }

    @Transactional
    public Rotation rotate(String rawToken) {
        Optional<RefreshToken> locked = refreshTokenRepository
                .findForRotationByTokenHashAndRevokedFalseAndExpiresAtAfter(hash(rawToken), Instant.now());
        if (locked.isEmpty()) {
            locked = refreshTokenRepository.findForRotationByTokenHash(rawToken)
                    .filter(t -> !Boolean.TRUE.equals(t.getRevoked()) && t.getExpiresAt().isAfter(Instant.now()));
            locked.ifPresent(legacy -> legacy.setTokenHash(hash(rawToken)));
        }
        RefreshToken current = locked
                .orElseThrow(() -> new AuthenticationException("Refresh token is not recognized or has been revoked"));
        verifyExpiration(current);
        current.setRevoked(true);
        refreshTokenRepository.saveAndFlush(current);
        AppUser user = current.getUser();
        return new Rotation(user, createRefreshToken(user.getId()));
    }

    public record Rotation(com.securesphere.model.AppUser user, String rawToken) {}
}
