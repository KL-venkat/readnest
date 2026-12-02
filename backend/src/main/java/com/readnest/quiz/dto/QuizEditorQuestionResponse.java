package com.readnest.quiz.dto;

import java.util.Map;
import java.util.UUID;

public record QuizEditorQuestionResponse(
        UUID questionId,
        QuizQuestionType type,
        int correctOptionIndex,
        int sortOrder,
        Map<String, QuizTranslationWriteRequest> translations
) {
}
