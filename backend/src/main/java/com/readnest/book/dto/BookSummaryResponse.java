// Purpose: expose a selected language edition with its translations and genres.
package com.readnest.book.dto;

import java.util.List;
import java.util.UUID;

public record BookSummaryResponse(
        UUID bookId,
        UUID editionId,
        String languageCode,
        String title,
        String description,
        String coverUrl,
        String readingLevel,
        int pageCount,
        String license,
        String sourceUrl,
        List<AvailableLanguageResponse> availableLanguages,
        List<BookGenreResponse> genres
) {
}
