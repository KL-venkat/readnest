package com.readnest.quiz.dto;

import java.util.List;
import java.util.UUID;

public record QuizAnswerResultResponse(
        UUID questionId,
        QuizQuestionType type,
        String questionText,
        List<String> options,
        int selectedOptionIndex,
        int correctOptionIndex,
        boolean correct,
        String explanation,
        int sortOrder
) {
}
