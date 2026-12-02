package com.readnest.admin.service;

import com.readnest.admin.dto.AdminPasswordResetRequest;
import com.readnest.admin.dto.AdminUserCreateRequest;
import com.readnest.admin.dto.AdminUserResponse;
import com.readnest.common.dto.PageResponse;
import com.readnest.common.exception.ApiException;
import com.readnest.common.security.Role;
import com.readnest.language.repository.LanguageRepository;
import com.readnest.user.entity.UserEntity;
import com.readnest.user.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class AdminUserService {
    private final UserRepository userRepository;
    private final LanguageRepository languageRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;
    private final AdminAuditService auditService;

    public AdminUserService(
            UserRepository userRepository,
            LanguageRepository languageRepository,
            PasswordEncoder passwordEncoder,
            JdbcTemplate jdbcTemplate,
            AdminAuditService auditService
    ) {
        this.userRepository = userRepository;
        this.languageRepository = languageRepository;
        this.passwordEncoder = passwordEncoder;
        this.jdbcTemplate = jdbcTemplate;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> list(String search, Role role, Boolean enabled, int page, int size) {
        String normalizedSearch = search == null || search.isBlank() ? null : search.trim();
        return PageResponse.from(userRepository.searchAdminUsers(
                role,
                enabled,
                normalizedSearch,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))
        ).map(this::toResponse));
    }

    @Transactional
    public AdminUserResponse create(AdminUserCreateRequest request, String actorEmail) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException("ADMIN_USER_EMAIL_EXISTS", "admin.user.email_exists", HttpStatus.CONFLICT);
        }
        ensurePasswordLength(request.password());
        String languageCode = request.preferredLanguageCode().toLowerCase(Locale.ROOT);
        if (!languageRepository.existsByCodeAndEnabledTrue(languageCode)) {
            throw new ApiException(
                    "LANGUAGE_NOT_SUPPORTED",
                    "book.language_not_supported",
                    HttpStatus.BAD_REQUEST
            );
        }

        UserEntity user = new UserEntity();
        user.setEmail(email);
        user.setDisplayName(request.displayName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role());
        user.setPreferredLanguageCode(languageCode);
        user = userRepository.saveAndFlush(user);
        auditService.record(actorEmail, "USER_CREATED", "USER", user.getId().toString(),
                Map.of("role", user.getRole().name()));
        return toResponse(user);
    }

    @Transactional
    public AdminUserResponse setEnabled(UUID userId, boolean enabled, String actorEmail) {
        UserEntity user = requireUser(userId);
        if (!enabled && user.getEmail().equalsIgnoreCase(actorEmail)) {
            throw new ApiException(
                    "ADMIN_SELF_DEACTIVATION",
                    "admin.user.self_deactivation",
                    HttpStatus.CONFLICT
            );
        }
        if (user.isEnabled() != enabled) {
            user.setEnabled(enabled);
            userRepository.save(user);
            if (!enabled) revokeRefreshTokens(userId);
            auditService.record(actorEmail, enabled ? "USER_REACTIVATED" : "USER_DEACTIVATED",
                    "USER", userId.toString(), Map.of("enabled", enabled));
        }
        return toResponse(user);
    }

    @Transactional
    public AdminUserResponse setRole(UUID userId, Role role, String actorEmail) {
        UserEntity user = requireUser(userId);
        if (user.getEmail().equalsIgnoreCase(actorEmail) && role != Role.ADMIN) {
            throw new ApiException(
                    "ADMIN_SELF_DEMOTION",
                    "admin.user.self_demotion",
                    HttpStatus.CONFLICT
            );
        }
        if (user.getRole() != role) {
            Role previousRole = user.getRole();
            user.setRole(role);
            userRepository.save(user);
            revokeRefreshTokens(userId);
            auditService.record(actorEmail, "USER_ROLE_CHANGED", "USER", userId.toString(),
                    Map.of("from", previousRole.name(), "to", role.name()));
        }
        return toResponse(user);
    }

    @Transactional
    public void resetPassword(UUID userId, AdminPasswordResetRequest request, String actorEmail) {
        UserEntity user = requireUser(userId);
        ensurePasswordLength(request.password());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        userRepository.save(user);
        revokeRefreshTokens(userId);
        auditService.record(actorEmail, "USER_PASSWORD_RESET", "USER", userId.toString(), Map.of());
    }

    private UserEntity requireUser(UUID userId) {
        return userRepository.findById(userId).orElseThrow(() ->
                new ApiException("ADMIN_USER_NOT_FOUND", "admin.user.not_found", HttpStatus.NOT_FOUND));
    }

    private AdminUserResponse toResponse(UserEntity user) {
        return new AdminUserResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getRole(),
                user.getPreferredLanguageCode(),
                user.isEnabled(),
                user.getCreatedAt()
        );
    }

    private void revokeRefreshTokens(UUID userId) {
        jdbcTemplate.update("""
                UPDATE refresh_token SET revoked_at = CURRENT_TIMESTAMP
                WHERE user_id = ? AND revoked_at IS NULL
                """, userId);
    }

    private void ensurePasswordLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException("VALIDATION_FAILED", "validation.password", HttpStatus.BAD_REQUEST);
        }
    }
}
