package com.readnest.teacher.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record AssignmentWriteRequest(
        @NotNull UUID editionId,
        LocalDate dueDate,
        @Size(max = 2000) String note,
        List<UUID> studentIds,
        @Min(1) @Max(20) Integer maxQuizAttempts
) {
}
