package com.readnest.book.dto;

import java.util.UUID;

public record BookPageResponse(
        UUID bookId,
        UUID editionId,
        String languageCode,
        String direction,
        int pageNumber,
        int pageCount,
        String textContent,
        String imageUrl,
        String audioUrl
) {
}
