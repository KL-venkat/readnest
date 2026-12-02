package com.readnest.admin.dto;

import com.readnest.common.security.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AdminUserCreateRequest(
        @NotBlank(message = "{validation.not_blank}")
        @Email(message = "{validation.email}")
        @Size(max = 320, message = "{validation.size}")
        String email,
        @NotBlank(message = "{validation.not_blank}")
        @Size(max = 120, message = "{validation.size}")
        String displayName,
        @NotBlank(message = "{validation.not_blank}")
        @Size(min = 12, max = 72, message = "{validation.password}")
        String password,
        @NotNull(message = "{validation.not_blank}") Role role,
        @NotBlank(message = "{validation.not_blank}")
        @Pattern(regexp = "[a-z]{2,10}", message = "{validation.language}")
        String preferredLanguageCode
) {
}
