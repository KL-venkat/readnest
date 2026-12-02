package com.readnest.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record AdminLanguageUpdateRequest(
        boolean enabled,
        @NotBlank(message = "{validation.not_blank}")
        @Pattern(regexp = "LTR|RTL", message = "{validation.format}")
        String direction
) {
}
