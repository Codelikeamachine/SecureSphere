package com.vultracker.service;

import com.vultracker.dto.FirstLoginPasswordRequest;
import com.vultracker.dto.LoginRequest;
import com.vultracker.dto.LoginResponse;
import com.vultracker.dto.RegisterRequest;
import com.vultracker.exception.AuthenticationException;
import com.vultracker.exception.ConflictException;
import com.vultracker.model.AppUser;
import com.vultracker.model.RefreshToken;
import com.vultracker.model.Role;
import com.vultracker.repository.AppUserRepository;
import com.vultracker.repository.RefreshTokenRepository;
import com.vultracker.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class AuthService {

    private static final Logger logger = LoggerFactory.getLogger(AuthService.class);

    private final AppUserRepository appUserRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final long refreshTokenTtlHours;

    public AuthService(AppUserRepository appUserRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       AuditService auditService,
                       @Value("${app.auth.refresh-token-ttl-hours:168}") long refreshTokenTtlHours) {
        this.appUserRepository = appUserRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
        this.refreshTokenTtlHours = refreshTokenTtlHours;
    }

    @Transactional
    public LoginResult login(LoginRequest request) {
        AppUser user = appUserRepository.findByUsernameIgnoreCase(request.getUsername().trim())
                .orElseThrow(() -> new BadCredentialsException("Invalid username or password"));

        if (Boolean.TRUE.equals(user.getPasswordSetupRequired())) {
            boolean isSaBootstrap = "sa".equalsIgnoreCase(user.getUsername())
                    && "1234".equals(request.getPassword());
            if (!isSaBootstrap) {
                throw new BadCredentialsException("Invalid username or password");
            }
            return new LoginResult(
                    LoginResponse.builder()
                            .accessToken(null)
                            .tokenType("Bearer")
                            .expiresIn(0)
                            .username(user.getUsername())
                            .role(user.getRole().name())
                            .passwordSetupRequired(true)
                            .build(),
                    null
            );
        }

        if (!StringUtils.hasText(user.getPasswordHash()) || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid username or password");
        }

        TokenPair tokenPair = issueTokens(user);

        logger.info("User {} logged in successfully", user.getUsername());
        auditService.log(user, "AUTH_LOGIN", "User logged in");

        return new LoginResult(
                LoginResponse.builder()
                        .accessToken(tokenPair.accessToken())
                        .tokenType("Bearer")
                        .expiresIn(jwtService.getAccessTokenTtlSeconds())
                        .username(user.getUsername())
                        .role(user.getRole().name())
                        .passwordSetupRequired(Boolean.TRUE.equals(user.getPasswordSetupRequired()))
                        .build(),
                tokenPair.rawRefreshToken()
        );
    }

    @Transactional
    public LoginResult setupPasswordAndLogin(FirstLoginPasswordRequest request) {
        AppUser user = appUserRepository.findByUsernameIgnoreCase(request.getUsername().trim())
                .orElseThrow(() -> new AuthenticationException("User not found"));

        if (!Boolean.TRUE.equals(user.getPasswordSetupRequired())) {
            throw new AuthenticationException("Password setup is not required for this user");
        }
        if (!StringUtils.hasText(request.getPassword()) || request.getPassword().trim().length() < 4) {
            throw new AuthenticationException("Password must be at least 4 characters");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getPassword().trim()));
        user.setPasswordSetupRequired(Boolean.FALSE);
        appUserRepository.save(user);
        auditService.log(user, "AUTH_PASSWORD_SETUP", "First-login password configured");
        auditService.notify(user, "Password updated", "Your account password has been set successfully.");

        TokenPair tokenPair = issueTokens(user);

        return new LoginResult(
                LoginResponse.builder()
                        .accessToken(tokenPair.accessToken())
                        .tokenType("Bearer")
                        .expiresIn(jwtService.getAccessTokenTtlSeconds())
                        .username(user.getUsername())
                        .role(user.getRole().name())
                        .passwordSetupRequired(false)
                        .build(),
                tokenPair.rawRefreshToken()
        );
    }

    @Transactional
    public LoginResult refresh(String refreshToken) {
        if (!StringUtils.hasText(refreshToken)) {
            throw new AuthenticationException("Refresh token is required");
        }

        String hash = hashToken(refreshToken);
        RefreshToken storedToken = refreshTokenRepository
                .findByTokenHashAndRevokedFalseAndExpiresAtAfter(hash, LocalDateTime.now())
                .orElseThrow(() -> new AuthenticationException("Invalid refresh token"));

        AppUser user = storedToken.getUser();
        storedToken.setRevoked(true);
        refreshTokenRepository.save(storedToken);
        auditService.log(user, "AUTH_REFRESH", "Access token refreshed");

        TokenPair tokenPair = issueTokens(user);
        return new LoginResult(
                LoginResponse.builder()
                        .accessToken(tokenPair.accessToken())
                        .tokenType("Bearer")
                        .expiresIn(jwtService.getAccessTokenTtlSeconds())
                        .username(user.getUsername())
                        .role(user.getRole().name())
                        .passwordSetupRequired(Boolean.TRUE.equals(user.getPasswordSetupRequired()))
                        .build(),
                tokenPair.rawRefreshToken()
        );
    }

    @Transactional(readOnly = true)
    public AppUser resolveByUsername(String username) {
        return appUserRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new AuthenticationException("User not found"));
    }

    @Transactional
    public void logout(String refreshToken) {
        if (!StringUtils.hasText(refreshToken)) {
            return;
        }
        String hash = hashToken(refreshToken);
        Optional<RefreshToken> stored = refreshTokenRepository.findByTokenHashAndRevokedFalseAndExpiresAtAfter(hash, LocalDateTime.now());
        stored.ifPresent(refresh -> {
            refresh.setRevoked(true);
            refreshTokenRepository.save(refresh);
            auditService.log(refresh.getUser(), "AUTH_LOGOUT", "User logged out");
        });
    }

    @Transactional(readOnly = true)
    public LoginResponse validateAccessToken(String accessToken) {
        String username = jwtService.parse(accessToken).getSubject();
        AppUser user = resolveByUsername(username);
        return LoginResponse.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .expiresIn(jwtService.getAccessTokenTtlSeconds())
                .username(user.getUsername())
                .role(user.getRole().name())
                .passwordSetupRequired(Boolean.TRUE.equals(user.getPasswordSetupRequired()))
                .build();
    }

    @Transactional
    public void register(RegisterRequest request) {
        String username = request.getUsername().trim();
        String email = request.getEmail().trim().toLowerCase();
        if (appUserRepository.existsByUsername(username)) {
            throw new ConflictException("Username already exists");
        }
        if (appUserRepository.existsByEmail(email)) {
            throw new ConflictException("Email already exists");
        }

        AppUser user = AppUser.builder()
                .username(username)
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .passwordSetupRequired(false)
                .role(Role.VIEWER)
                .build();

        appUserRepository.save(user);

        logger.info("User {} registered successfully with VIEWER role", user.getUsername());
        auditService.log(user, "AUTH_REGISTER", "User registered with VIEWER role");
        auditService.notify(user, "Welcome to VulTracker", "Your account is active with VIEWER access.");
    }

    public String resolveToken(String authorizationHeader) {
        if (!StringUtils.hasText(authorizationHeader) || !authorizationHeader.startsWith("Bearer ")) {
            throw new AuthenticationException("Authorization header is missing or invalid");
        }
        return authorizationHeader.substring(7);
    }

    private TokenPair issueTokens(AppUser user) {
        String accessToken = jwtService.createAccessToken(user);
        String rawRefreshToken = java.util.UUID.randomUUID() + "." + java.util.UUID.randomUUID();
        refreshTokenRepository.save(RefreshToken.builder()
                .user(user)
                .tokenHash(hashToken(rawRefreshToken))
                .expiresAt(LocalDateTime.now().plusHours(refreshTokenTtlHours))
                .revoked(false)
                .build());
        return new TokenPair(accessToken, rawRefreshToken);
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public record LoginResult(LoginResponse response, String refreshToken) {
    }

    private record TokenPair(String accessToken, String rawRefreshToken) {
    }
}
