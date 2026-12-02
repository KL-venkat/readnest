package com.readnest.student.dto;

import java.time.LocalDate;

public record ReadingStreakResponse(
        int currentDays,
        int longestDays,
        LocalDate lastReadDate
) {
}
