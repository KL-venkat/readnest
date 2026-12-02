package com.readnest.teacher.dto;

import java.util.List;

public record TeacherClassDetailResponse(
        TeacherClassResponse classroom,
        List<ClassStudentResponse> students,
        List<TeacherAssignmentResponse> assignments
) {
}
