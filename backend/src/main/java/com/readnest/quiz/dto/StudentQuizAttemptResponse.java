package com.readnest.quiz.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record StudentQuizAttemptResponse(
        UUID attemptId,
        UUID quizId,
        String languageUsed,
        boolean completed,
        BigDecimal score,
        Integer timeTakenSeconds,
        List<StudentQuizQuestionResponse> questions,
        List<QuizAnswerResultResponse> results,
        List<String> newlyEarnedBadgeCodes
) {
}
