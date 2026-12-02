package com.readnest.gamification.dto;

import com.readnest.student.dto.ReadingStreakResponse;

import java.util.List;

public record StudentBadgesResponse(
        ReadingStreakResponse streak,
        List<StudentBadgeResponse> badges
) {
}
