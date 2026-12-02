package com.readnest.admin.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record ReorderBookPagesRequest(
        @NotNull(message = "{validation.not_blank}")
        @Size(max = 10000, message = "{validation.size}") List<UUID> pageIds
) {
}
