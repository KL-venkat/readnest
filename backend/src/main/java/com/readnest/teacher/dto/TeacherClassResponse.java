package com.readnest.teacher.dto;

import java.time.Instant;
import java.util.UUID;

public record TeacherClassResponse(
        UUID id,
        String name,
        String joinCode,
        Instant createdAt,
        Instant archivedAt,
        int studentCount,
        int assignmentCount,
        boolean leaderboardEnabled
) {
}
