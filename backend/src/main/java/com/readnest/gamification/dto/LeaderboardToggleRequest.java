package com.readnest.gamification.dto;

import jakarta.validation.constraints.NotNull;

public record LeaderboardToggleRequest(@NotNull Boolean enabled) {
}
