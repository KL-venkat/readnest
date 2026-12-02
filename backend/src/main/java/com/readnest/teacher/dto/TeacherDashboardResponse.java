package com.readnest.teacher.dto;

import java.util.List;

public record TeacherDashboardResponse(
        int classCount,
        int studentCount,
        int activeReadersThisWeek,
        int overdueAssignments,
        List<AssignmentCompletionResponse> completionByAssignment,
        List<DailyReadingTimeResponse> readingTimeTrend,
        List<ReadingLevelDistributionResponse> levelDistribution,
        List<TeacherClassResponse> classes
) {
}
