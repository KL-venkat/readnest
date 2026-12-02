package com.readnest.teacher.dto;

import java.time.LocalDate;
import java.util.UUID;

public record TeacherStudentAlertResponse(
        UUID studentId,
        String displayName,
        String email,
        LocalDate lastActivityDate,
        Integer inactiveDays,
        int overdueAssignmentCount
) {
}
