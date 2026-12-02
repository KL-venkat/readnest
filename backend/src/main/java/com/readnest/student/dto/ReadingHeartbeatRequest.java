package com.readnest.student.dto;

import jakarta.validation.constraints.Min;

public record ReadingHeartbeatRequest(@Min(value = 1, message = "{validation.range}") int currentPage) {
}
