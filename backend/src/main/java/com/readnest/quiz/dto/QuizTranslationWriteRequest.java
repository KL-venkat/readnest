package com.readnest.quiz.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record QuizTranslationWriteRequest(
        @NotBlank @Size(max = 2000) String questionText,
        @NotBlank @Size(max = 4000) String explanation,
        @NotEmpty List<@NotBlank @Size(max = 500) String> options
) {
}
