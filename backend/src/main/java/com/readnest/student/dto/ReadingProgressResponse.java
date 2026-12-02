package com.readnest.student.dto;

import java.time.Instant;
import java.util.UUID;

public record ReadingProgressResponse(
        UUID bookId,
        int lastPage,
        int pageCount,
        String status,
        Instant updatedAt
) {
}
