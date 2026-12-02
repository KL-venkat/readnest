// Purpose: accept a refresh token for token rotation or logout.
package com.readnest.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefreshRequest(
        @NotBlank(message = "{validation.not_blank}")
        @Size(max = 256, message = "{validation.size}")
        String refreshToken
) {
}
