package com.readnest.teacher.dto;

import java.time.Instant;
import java.util.UUID;

public record BookReadingHistoryResponse(
        UUID bookId,
        String title,
        String readingLevel,
        String status,
        int lastPage,
        int pageCount,
        long secondsSpent,
        Instant lastActivityAt
) {
}
