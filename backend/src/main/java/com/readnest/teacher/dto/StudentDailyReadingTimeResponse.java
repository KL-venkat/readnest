package com.readnest.teacher.dto;

import java.time.LocalDate;
import java.util.UUID;

public record StudentDailyReadingTimeResponse(
        UUID studentId,
        String displayName,
        LocalDate date,
        long seconds
) {
}
