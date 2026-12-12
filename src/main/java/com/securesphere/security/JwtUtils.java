package com.securesphere.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.security.SecureRandom;
import jakarta.annotation.PostConstruct;

@Component
public class JwtUtils {
    private static final Logger logger = LoggerFactory.getLogger(JwtUtils.class);
    private static final SecretKey EPHEMERAL_LOCAL_KEY = makeEphemeralLocalKey();

    @Value("${app.jwt.secret:${securesphere.app.jwtSecret:${vultracker.app.jwtSecret:}}}")
    private String jwtSecret;

    @Value("${app.jwt.access-token-ttl-seconds:0}")
    private long accessTokenTtlSeconds;

    @Value("${securesphere.app.jwtExpirationMs:${vultracker.app.jwtExpirationMs:0}}")
    private long legacyJwtExpirationMs;

    @Value("${spring.profiles.active:}")
    private String activeProfiles;

    @PostConstruct
    void validateProductionSecret() {
        if (activeProfiles.contains("prod")) {
            if (jwtSecret == null || jwtSecret.isBlank()) throw new IllegalStateException("JWT_SECRET is required in production");
            key();
        }
    }

    public String generateJwtToken(Authentication authentication) {

        try {
            UserDetailsImpl userPrincipal = (UserDetailsImpl) authentication.getPrincipal();
            return Jwts.builder()
                    .setSubject((userPrincipal.getUsername()))
                    .setIssuedAt(new Date())
                    .setExpiration(new Date((new Date()).getTime() + resolveExpirationMs()))
                    .signWith(key(), SignatureAlgorithm.HS256)
                    .compact();
        }
        catch (Exception e) {
            logger.error("Error generating JWT token: {}", e.getMessage());
            throw new RuntimeException("Failed to generate JWT token", e);
        }
    }

    public String generateTokenFromUsername(String username) {
        try {
            return Jwts.builder()
                    .setSubject(username)
                    .setIssuedAt(new Date())
                    .setExpiration(new Date((new Date()).getTime() + resolveExpirationMs()))
                    .signWith(key(), SignatureAlgorithm.HS256)
                    .compact();
        }
        catch (Exception e) {
            logger.error("Error generating JWT token: {}", e.getMessage());
        }
        return null;
    }

    private long resolveExpirationMs() {
        if (accessTokenTtlSeconds > 0) {
            return accessTokenTtlSeconds * 1000L;
        }
        if (legacyJwtExpirationMs > 0) {
            return legacyJwtExpirationMs;
        }
        return 900_000L;
    }

    private SecretKey key() {
        if (jwtSecret == null || jwtSecret.isBlank()) {
            logger.warn("JWT_SECRET is unset; using an ephemeral process key. Set JWT_SECRET for persistent sessions.");
            return EPHEMERAL_LOCAL_KEY;
        }

        try {
            return Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret));
        } catch (RuntimeException ex) {
            return Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static SecretKey makeEphemeralLocalKey() {
        byte[] secret = new byte[32];
        new SecureRandom().nextBytes(secret);
        return Keys.hmacShaKeyFor(secret);
    }

    public boolean validateJwtToken(String authToken) {
        try {
            Jwts.parser().verifyWith(key()).build().parseSignedClaims(authToken);
            return true;
        } catch (MalformedJwtException e) {
            logger.error("Invalid JWT token: {}", e.getMessage());
        } catch (ExpiredJwtException e) {
            logger.error("JWT token is expired: {}", e.getMessage());
        } catch (UnsupportedJwtException e) {
            logger.error("JWT token is unsupported: {}", e.getMessage());
        } catch (IllegalArgumentException e) {
            logger.error("JWT claims string is empty: {}", e.getMessage());
        }

        return false;
    }

    public String getUserNameFromJwtToken(String token) {
        try {
            return Jwts.parser().verifyWith(key()).build().parseSignedClaims(token).getPayload().getSubject();
        } catch (JwtException e) {
            logger.error("Error extracting username from JWT: {}", e.getMessage());
            throw new RuntimeException("Failed to extract username from JWT", e);
        }
    }
}
