package com.readnest.teacher.dto;

import java.time.LocalDate;
import java.util.UUID;

public record AssignmentCompletionResponse(
        UUID assignmentId,
        UUID classId,
        String className,
        String bookTitle,
        LocalDate dueDate,
        int completedStudents,
        int totalStudents,
        double completionRate
) {
}
