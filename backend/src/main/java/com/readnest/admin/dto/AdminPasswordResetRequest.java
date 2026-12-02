package com.readnest.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminPasswordResetRequest(
        @NotBlank(message = "{validation.not_blank}")
        @Size(min = 12, max = 72, message = "{validation.password}")
        String password
) {
}
