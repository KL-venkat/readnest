// Purpose: register users and manage login and rotating refresh tokens.
package com.readnest.auth.service;

import com.readnest.auth.dto.AuthResponse;
import com.readnest.auth.dto.LoginRequest;
import com.readnest.auth.dto.PreferredLanguageRequest;
import com.readnest.auth.dto.RefreshRequest;
import com.readnest.auth.dto.RegisterRequest;
import com.readnest.auth.dto.UserProfileResponse;
import com.readnest.auth.entity.RefreshTokenEntity;
import com.readnest.auth.repository.RefreshTokenRepository;
import com.readnest.common.exception.ApiException;
import com.readnest.common.security.Role;
import com.readnest.user.entity.UserEntity;
import com.readnest.user.mapper.UserMapper;
import com.readnest.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class AuthService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserMapper userMapper;
    private final Duration refreshTokenTtl;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            AuthenticationManager authenticationManager,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            UserMapper userMapper,
            @Value("${readnest.jwt.refresh-token-ttl}") Duration refreshTokenTtl
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.authenticationManager = authenticationManager;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.userMapper = userMapper;
        this.refreshTokenTtl = refreshTokenTtl;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException("VALIDATION_FAILED", "validation.password", HttpStatus.BAD_REQUEST);
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException("EMAIL_EXISTS", "auth.email_exists", HttpStatus.CONFLICT);
        }

        UserEntity user = new UserEntity();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setDisplayName(request.displayName().trim());
        user.setRole(Role.STUDENT);
        user.setPreferredLanguageCode(
                request.preferredLanguageCode() == null ? "en" : request.preferredLanguageCode()
        );
        user = userRepository.saveAndFlush(user);
        return issueTokens(user);
    }

    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadCredentialsException("Invalid credentials");
        }
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.password())
        );
        UserEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(
                        "INVALID_CREDENTIALS",
                        "auth.invalid_credentials",
                        HttpStatus.UNAUTHORIZED
                ));
        return issueTokens(user);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        Instant now = Instant.now();
        RefreshTokenEntity oldToken = refreshTokenRepository
                .findActiveByTokenHashForUpdate(hashToken(request.refreshToken()))
                .filter(token -> token.getExpiresAt().isAfter(now))
                .orElseThrow(this::invalidRefreshToken);
        UserEntity user = userRepository.findById(oldToken.getUserId())
                .orElseThrow(this::invalidRefreshToken);

        oldToken.setRevokedAt(now);
        refreshTokenRepository.save(oldToken);
        return issueTokens(user);
    }

    @Transactional
    public void logout(RefreshRequest request, String email) {
        UserEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(
                        "UNAUTHENTICATED",
                        "error.unauthenticated",
                        HttpStatus.UNAUTHORIZED
                ));
        refreshTokenRepository.findActiveByTokenHashForUpdate(hashToken(request.refreshToken()))
                .filter(token -> token.getUserId().equals(user.getId()))
                .ifPresent(token -> {
                    token.setRevokedAt(Instant.now());
                    refreshTokenRepository.save(token);
                });
    }

    @Transactional(readOnly = true)
    public UserProfileResponse profile(String email) {
        UserEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(
                        "UNAUTHENTICATED",
                        "error.unauthenticated",
                        HttpStatus.UNAUTHORIZED
                ));
        return userMapper.toProfileResponse(user);
    }

    @Transactional
    public UserProfileResponse updatePreferredLanguage(String email, PreferredLanguageRequest request) {
        UserEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(
                        "UNAUTHENTICATED",
                        "error.unauthenticated",
                        HttpStatus.UNAUTHORIZED
                ));
        user.setPreferredLanguageCode(request.preferredLanguageCode());
        return userMapper.toProfileResponse(userRepository.save(user));
    }

    private AuthResponse issueTokens(UserEntity user) {
        byte[] randomToken = new byte[48];
        SECURE_RANDOM.nextBytes(randomToken);
        String rawRefreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomToken);

        RefreshTokenEntity refreshToken = new RefreshTokenEntity();
        refreshToken.setUserId(user.getId());
        refreshToken.setTokenHash(hashToken(rawRefreshToken));
        refreshToken.setExpiresAt(Instant.now().plus(refreshTokenTtl));
        refreshToken.setCreatedAt(Instant.now());
        refreshTokenRepository.save(refreshToken);

        return new AuthResponse(
                jwtService.createAccessToken(user.getEmail(), user.getRole()),
                rawRefreshToken,
                "Bearer",
                jwtService.getAccessTokenTtl().toSeconds(),
                userMapper.toProfileResponse(user)
        );
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime.", exception);
        }
    }

    private ApiException invalidRefreshToken() {
        return new ApiException(
                "INVALID_REFRESH_TOKEN",
                "auth.invalid_refresh",
                HttpStatus.UNAUTHORIZED
        );
    }
}
