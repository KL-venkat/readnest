package com.readnest.teacher.dto;

public record ReadingLevelDistributionResponse(
        String readingLevel,
        long studentCount
) {
}
