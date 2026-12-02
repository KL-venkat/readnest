package com.readnest.quiz.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TeacherQuizResultResponse(
        UUID attemptId,
        UUID studentId,
        String studentName,
        UUID quizId,
        String bookTitle,
        BigDecimal score,
        Integer timeTakenSeconds,
        Instant completedAt
) {
}
