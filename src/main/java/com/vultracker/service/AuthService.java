package com.vultracker.service;

import com.vultracker.dto.LoginRequest;
import com.vultracker.dto.LoginResponse;
import com.vultracker.dto.RegisterRequest;
import com.vultracker.exception.AuthenticationException;
import com.vultracker.exception.ConflictException;
import com.vultracker.model.AppUser;
import com.vultracker.model.Role;
import com.vultracker.model.Session;
import com.vultracker.repository.AppUserRepository;
import com.vultracker.repository.SessionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class AuthService {

    private static final Logger logger = LoggerFactory.getLogger(AuthService.class);

    private final AppUserRepository appUserRepository;
    private final SessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final int sessionExpiryHours;

    public AuthService(AppUserRepository appUserRepository,
                       SessionRepository sessionRepository,
                       PasswordEncoder passwordEncoder,
                       @Value("${app.session.expiry-hours:24}") int sessionExpiryHours) {
        this.appUserRepository = appUserRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.sessionExpiryHours = sessionExpiryHours;
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        AppUser user = appUserRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new BadCredentialsException("Invalid username or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid username or password");
        }

        deactivateActiveSessions(user);

        String sessionToken = UUID.randomUUID().toString();
        Session session = Session.builder()
                .user(user)
                .sessionToken(sessionToken)
                .expiresAt(LocalDateTime.now().plusHours(sessionExpiryHours))
                .isActive(true)
                .build();
        sessionRepository.save(session);

        logger.info("User {} logged in successfully", user.getUsername());

        return LoginResponse.builder()
                .sessionToken(sessionToken)
                .tokenType("Bearer")
                .expiresIn(sessionExpiryHours * 3600L)
                .username(user.getUsername())
                .role(user.getRole().name())
                .build();
    }

    @Transactional
    public void register(RegisterRequest request) {
        if (appUserRepository.existsByUsername(request.getUsername())) {
            throw new ConflictException("Username already exists");
        }
        if (appUserRepository.existsByEmail(request.getEmail())) {
            throw new ConflictException("Email already exists");
        }

        AppUser user = AppUser.builder()
                .username(request.getUsername().trim())
                .email(request.getEmail().trim().toLowerCase())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(Role.USER)
                .build();

        appUserRepository.save(user);
        logger.info("User {} registered successfully", user.getUsername());
    }

    @Transactional
    public void logout(String sessionToken) {
        if (!StringUtils.hasText(sessionToken)) {
            throw new AuthenticationException("Session token is required");
        }
        Session session = sessionRepository.findBySessionToken(sessionToken)
                .orElseThrow(() -> new AuthenticationException("Session not found"));
        session.setIsActive(false);
        sessionRepository.save(session);
    }

    @Transactional(readOnly = true)
    public AppUser validateSession(String sessionToken) {
        if (!StringUtils.hasText(sessionToken)) {
            throw new AuthenticationException("Session token is required");
        }
        Session session = sessionRepository.findBySessionToken(sessionToken)
                .orElseThrow(() -> new AuthenticationException("Invalid session"));

        if (!Boolean.TRUE.equals(session.getIsActive()) || session.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new AuthenticationException("Session expired or inactive");
        }

        return session.getUser();
    }

    public String resolveToken(String authorizationHeader) {
        if (!StringUtils.hasText(authorizationHeader) || !authorizationHeader.startsWith("Bearer ")) {
            throw new AuthenticationException("Authorization header is missing or invalid");
        }
        return authorizationHeader.substring(7);
    }

    private void deactivateActiveSessions(AppUser user) {
        List<Session> activeSessions = sessionRepository.findAllByUserAndIsActiveTrue(user);
        activeSessions.forEach(existingSession -> existingSession.setIsActive(false));
        if (!activeSessions.isEmpty()) {
            sessionRepository.saveAll(activeSessions);
        }
    }
}
