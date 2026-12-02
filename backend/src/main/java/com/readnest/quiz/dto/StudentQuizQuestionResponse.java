package com.readnest.quiz.dto;

import java.util.List;
import java.util.UUID;

public record StudentQuizQuestionResponse(
        UUID questionId,
        QuizQuestionType type,
        String questionText,
        List<String> options,
        int sortOrder
) {
}
