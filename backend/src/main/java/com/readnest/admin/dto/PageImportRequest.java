package com.readnest.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PageImportRequest(
        @NotNull(message = "{validation.not_blank}") PageImportFormat format,
        @NotBlank(message = "{validation.not_blank}")
        @Size(max = 5000000, message = "{validation.size}") String content,
        boolean allOrNothing
) {
}
