// Purpose: validate a book work's genre associations.
package com.readnest.book.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record BookWriteRequest(
        @NotNull(message = "{validation.not_blank}")
        @Size(max = 20, message = "{validation.size}")
        List<@Pattern(regexp = "[a-z0-9-]{1,80}", message = "{validation.format}") String> genreCodes
) {
}
