package com.readnest.quiz.dto;

import java.util.List;
import java.util.UUID;

public record QuizEditorResponse(
        UUID quizId,
        UUID bookId,
        String bookTitle,
        List<QuizEditorQuestionResponse> questions
) {
}
