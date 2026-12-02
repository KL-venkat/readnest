package com.readnest.student.dto;

import com.readnest.book.dto.BookSummaryResponse;

import java.time.LocalDate;
import java.util.UUID;

public record StudentAssignmentResponse(
        UUID assignmentId,
        String className,
        LocalDate dueDate,
        String note,
        String status,
        BookSummaryResponse book,
        int maxQuizAttempts
) {
}
