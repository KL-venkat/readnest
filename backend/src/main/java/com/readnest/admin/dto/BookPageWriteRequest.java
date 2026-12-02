package com.readnest.admin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BookPageWriteRequest(
        @Min(value = 1, message = "{validation.range}")
        @Max(value = 10000, message = "{validation.range}") int pageNumber,
        @NotNull(message = "{validation.not_blank}")
        @Size(max = 20000, message = "{validation.size}") String textContent,
        @Size(max = 2048, message = "{validation.size}") String imageUrl,
        @Size(max = 2048, message = "{validation.size}") String audioUrl
) {
}
