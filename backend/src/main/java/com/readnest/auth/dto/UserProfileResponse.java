// Purpose: expose safe user profile fields to authenticated clients.
package com.readnest.auth.dto;

import com.readnest.common.security.Role;

import java.util.UUID;

public record UserProfileResponse(
        UUID id,
        String email,
        String displayName,
        Role role,
        String preferredLanguageCode
) {
}
