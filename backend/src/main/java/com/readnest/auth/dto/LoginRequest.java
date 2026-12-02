// Purpose: validate credentials for account login.
package com.readnest.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "{validation.not_blank}")
        @Email(message = "{validation.email}")
        String email,
        @NotBlank(message = "{validation.not_blank}")
        String password
) {
}
