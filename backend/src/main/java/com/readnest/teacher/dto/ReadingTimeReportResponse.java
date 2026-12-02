package com.readnest.teacher.dto;

import java.util.List;

public record ReadingTimeReportResponse(
        int days,
        List<DailyReadingTimeResponse> dailyTotals,
        List<StudentDailyReadingTimeResponse> studentDailyTotals
) {
}
