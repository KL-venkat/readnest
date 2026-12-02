package com.readnest.gamification.service;

import com.readnest.student.dto.ReadingStreakResponse;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class ReadingStreakCalculator {
    public static final int MINIMUM_DAILY_SECONDS = 300;

    public ReadingStreakResponse calculate(
            List<DailyActivity> activities,
            ZoneId timeZone,
            Instant now
    ) {
        Map<LocalDate, Integer> secondsByDay = new HashMap<>();
        activities.forEach(activity ->
                secondsByDay.merge(activity.activityDate(), activity.seconds(), Integer::sum));
        Set<LocalDate> qualifyingDays = new HashSet<>();
        secondsByDay.forEach((day, seconds) -> {
            if (seconds >= MINIMUM_DAILY_SECONDS) qualifyingDays.add(day);
        });

        LocalDate today = now.atZone(timeZone).toLocalDate();
        int longest = 0;
        int run = 0;
        LocalDate previous = null;
        for (LocalDate day : qualifyingDays.stream().sorted().toList()) {
            run = previous != null && previous.plusDays(1).equals(day) ? run + 1 : 1;
            longest = Math.max(longest, run);
            previous = day;
        }

        LocalDate lastRead = qualifyingDays.stream().max(LocalDate::compareTo).orElse(null);
        if (lastRead == null || lastRead.isBefore(today.minusDays(1))) {
            return new ReadingStreakResponse(0, longest, lastRead);
        }

        LocalDate cursor = qualifyingDays.contains(today) ? today : today.minusDays(1);
        int current = 0;
        while (qualifyingDays.contains(cursor)) {
            current++;
            cursor = cursor.minusDays(1);
        }
        return new ReadingStreakResponse(current, longest, lastRead);
    }

    public LocalDate activityDate(Instant instant, ZoneId timeZone) {
        return instant.atZone(timeZone).toLocalDate();
    }

    public record DailyActivity(LocalDate activityDate, int seconds) {
    }
}
