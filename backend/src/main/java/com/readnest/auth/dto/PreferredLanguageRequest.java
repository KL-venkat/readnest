package com.readnest.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PreferredLanguageRequest(
        @NotBlank(message = "{validation.not_blank}")
        @Pattern(regexp = "en|hi|es|fr|ar|ta", message = "{validation.language}")
        String preferredLanguageCode
) {
}
