package com.readnest.gamification.dto;

import java.util.List;
import java.util.UUID;

public record ClassLeaderboardResponse(
        UUID classId,
        String className,
        boolean enabled,
        List<LeaderboardEntryResponse> entries
) {
}
