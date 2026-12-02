package com.readnest.teacher.dto;

import java.time.Instant;
import java.util.UUID;

public record StudentClassJoinResponse(
        UUID classId,
        String className,
        String teacherName,
        Instant joinedAt
) {
}
