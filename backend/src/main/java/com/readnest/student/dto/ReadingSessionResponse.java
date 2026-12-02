package com.readnest.student.dto;

import java.util.UUID;
import java.util.List;

public record ReadingSessionResponse(
        UUID sessionId,
        UUID bookId,
        UUID editionId,
        int lastPage,
        int pageCount,
        String status,
        List<String> newlyEarnedBadgeCodes
) {
}
