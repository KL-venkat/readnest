package com.readnest.gamification.service;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReadingStreakCalculatorTests {
    private final ReadingStreakCalculator calculator = new ReadingStreakCalculator();

    @Test
    void assignsActivityToTheLocalDateAcrossTimeZones() {
        Instant instant = Instant.parse("2025-01-02T01:00:00Z");

        assertThat(calculator.activityDate(instant, ZoneId.of("America/New_York")))
                .isEqualTo(LocalDate.parse("2025-01-01"));
        assertThat(calculator.activityDate(instant, ZoneId.of("Asia/Kolkata")))
                .isEqualTo(LocalDate.parse("2025-01-02"));
    }

    @Test
    void countsOnlyDaysWithAtLeastFiveMinutesAndUsesTheStudentLocalToday() {
        ZoneId zone = ZoneId.of("America/Los_Angeles");
        Instant now = Instant.parse("2025-03-10T06:30:00Z");
        LocalDate yesterday = LocalDate.parse("2025-03-08");
        LocalDate today = LocalDate.parse("2025-03-09");

        var shortDay = calculator.calculate(
                List.of(new ReadingStreakCalculator.DailyActivity(today, 299)),
                zone,
                now
        );
        assertThat(shortDay.currentDays()).isZero();
        assertThat(shortDay.longestDays()).isZero();

        var twoDayStreak = calculator.calculate(List.of(
                new ReadingStreakCalculator.DailyActivity(yesterday, 300),
                new ReadingStreakCalculator.DailyActivity(today, 300)
        ), zone, now);
        assertThat(twoDayStreak.currentDays()).isEqualTo(2);
        assertThat(twoDayStreak.longestDays()).isEqualTo(2);
    }
}
