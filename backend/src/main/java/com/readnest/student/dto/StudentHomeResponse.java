package com.readnest.student.dto;

import com.readnest.book.dto.BookSummaryResponse;

import java.util.List;

public record StudentHomeResponse(
        String readingLevel,
        List<ContinueReadingResponse> continueReading,
        List<StudentAssignmentResponse> assignmentsDueSoon,
        ReadingStreakResponse streak,
        List<BookSummaryResponse> recommendations
) {
}
