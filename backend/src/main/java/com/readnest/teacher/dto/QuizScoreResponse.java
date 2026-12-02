package com.readnest.teacher.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record QuizScoreResponse(
        UUID attemptId,
        String bookTitle,
        BigDecimal score,
        Instant completedAt
) {
}
