// Purpose: expose safe book edition fields to administrative clients.
package com.readnest.book.dto;

import java.util.UUID;

public record BookEditionResponse(
        UUID id,
        UUID bookId,
        String languageCode,
        String title,
        String description,
        String coverUrl,
        String readingLevel,
        int pageCount,
        String license,
        String sourceUrl,
        EditionStatus status
) {
}
