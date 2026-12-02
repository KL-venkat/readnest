package com.readnest.teacher.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ClassWriteRequest(
        @NotBlank @Size(max = 160) String name
) {
}
