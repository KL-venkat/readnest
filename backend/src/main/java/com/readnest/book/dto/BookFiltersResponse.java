package com.readnest.book.dto;

import java.util.List;

public record BookFiltersResponse(
        List<AvailableLanguageResponse> languages,
        List<String> readingLevels,
        List<BookGenreResponse> genres
) {
}
