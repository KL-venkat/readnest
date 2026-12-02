package com.readnest.gamification.dto;

import java.util.UUID;

public record LeaderboardEntryResponse(
        UUID studentId,
        String firstName,
        int points,
        int rank
) {
}
