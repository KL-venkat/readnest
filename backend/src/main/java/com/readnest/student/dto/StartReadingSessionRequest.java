package com.readnest.student.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record StartReadingSessionRequest(
        @NotNull UUID editionId,
        @Size(max = 64) String timeZone
) {
}
