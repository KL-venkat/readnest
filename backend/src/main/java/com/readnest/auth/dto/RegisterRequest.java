// Purpose: validate the data required to create a student account.
package com.readnest.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "{validation.not_blank}")
        @Size(max = 120, message = "{validation.size}")
        String displayName,
        @NotBlank(message = "{validation.not_blank}")
        @Email(message = "{validation.email}")
        @Size(max = 320, message = "{validation.size}")
        String email,
        @NotBlank(message = "{validation.not_blank}")
        @Size(min = 12, max = 72, message = "{validation.password}")
        String password,
        @Pattern(regexp = "en|hi|es|fr|ar|ta", message = "{validation.language}")
        String preferredLanguageCode
) {
}
