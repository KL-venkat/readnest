// Purpose: validate fields supplied when creating or updating a book edition.
package com.readnest.book.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record BookEditionWriteRequest(
        @NotBlank(message = "{validation.not_blank}")
        @Pattern(regexp = "[a-z]{2,10}", message = "{validation.language}")
        @Size(max = 10, message = "{validation.size}")
        String languageCode,
        @NotBlank(message = "{validation.not_blank}") @Size(max = 240, message = "{validation.size}") String title,
        @Size(max = 10000, message = "{validation.size}") String description,
        @Size(max = 2048, message = "{validation.size}") String coverUrl,
        @Size(max = 40, message = "{validation.size}") String readingLevel,
        @Min(value = 0, message = "{validation.range}")
        @Max(value = 10000, message = "{validation.range}") int pageCount,
        @NotBlank(message = "{validation.not_blank}") @Size(max = 120, message = "{validation.size}") String license,
        @NotBlank(message = "{validation.not_blank}") @Size(max = 2048, message = "{validation.size}") String sourceUrl,
        EditionStatus status
) {
}
