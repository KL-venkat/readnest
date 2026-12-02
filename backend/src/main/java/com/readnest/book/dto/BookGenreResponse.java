// Purpose: expose a localized genre label in library responses.
package com.readnest.book.dto;

public record BookGenreResponse(
        String code,
        String name
) {
}
