package com.readnest.teacher.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record JoinClassRequest(
        @NotBlank @Size(max = 16) String joinCode
) {
}
