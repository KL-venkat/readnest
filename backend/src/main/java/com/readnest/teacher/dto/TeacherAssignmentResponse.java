package com.readnest.teacher.dto;

import com.readnest.book.dto.BookSummaryResponse;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record TeacherAssignmentResponse(
        UUID assignmentId,
        UUID classId,
        BookSummaryResponse book,
        LocalDate dueDate,
        String note,
        int completedStudents,
        int totalStudents,
        double completionRate,
        List<UUID> studentIds,
        int maxQuizAttempts
) {
}
