package com.readnest.admin.dto;

import com.readnest.common.security.Role;

import java.time.Instant;
import java.util.UUID;

public record AdminUserResponse(
        UUID id,
        String email,
        String displayName,
        Role role,
        String preferredLanguageCode,
        boolean enabled,
        Instant createdAt
) {
}
