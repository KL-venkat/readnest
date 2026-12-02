package com.readnest.gamification.dto;

import java.time.Instant;

public record StudentBadgeResponse(
        String code,
        String name,
        String description,
        boolean earned,
        Instant awardedAt
) {
}
