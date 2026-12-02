package com.readnest.quiz.dto;

import java.util.UUID;

public record StudentQuizResponse(
        UUID quizId,
        UUID bookId,
        UUID assignmentId,
        String requestedLanguage,
        String languageUsed,
        boolean fellBackToEnglish,
        int questionCount,
        Integer attemptsRemaining
) {
}
