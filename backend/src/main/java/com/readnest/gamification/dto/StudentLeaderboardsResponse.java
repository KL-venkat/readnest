package com.readnest.gamification.dto;

import java.util.List;

public record StudentLeaderboardsResponse(List<ClassLeaderboardResponse> classes) {
}
