package com.readnest.teacher.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record TeacherStudentProgressResponse(
        UUID studentId,
        String displayName,
        String email,
        LocalDate lastActivityDate,
        List<BookReadingHistoryResponse> readingHistory,
        List<QuizScoreResponse> quizScores
) {
}
