package com.readnest.quiz.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record QuizQuestionWriteRequest(
        @NotNull QuizQuestionType type,
        @Min(0) int correctOptionIndex,
        @Min(0) int sortOrder,
        @NotEmpty Map<String, @Valid QuizTranslationWriteRequest> translations
) {
}
