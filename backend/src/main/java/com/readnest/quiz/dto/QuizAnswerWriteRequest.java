package com.readnest.quiz.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record QuizAnswerWriteRequest(
        @NotNull UUID questionId,
        @Min(0) int selectedOptionIndex
) {
}
