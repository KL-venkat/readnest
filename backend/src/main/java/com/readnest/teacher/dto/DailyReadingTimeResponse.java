package com.readnest.teacher.dto;

import java.time.LocalDate;

public record DailyReadingTimeResponse(
        LocalDate date,
        long seconds
) {
}
