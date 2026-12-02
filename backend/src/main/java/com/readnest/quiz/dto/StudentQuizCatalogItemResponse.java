package com.readnest.quiz.dto;

import java.util.UUID;

public record StudentQuizCatalogItemResponse(
        UUID quizId,
        UUID bookId,
        String bookTitle,
        String languageUsed,
        boolean fellBackToEnglish,
        UUID assignmentId,
        int questionCount,
        Integer attemptsRemaining
) {
}
