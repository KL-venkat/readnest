package com.readnest.teacher.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ClassStudentResponse(
        UUID studentId,
        String displayName,
        String email,
        Instant joinedAt,
        LocalDate lastActivityDate,
        String readingLevel,
        long secondsSpent,
        int completedAssignments,
        int totalAssignments,
        String status
) {
}
