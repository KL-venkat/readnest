// Purpose: expose a published language option for a book work.
package com.readnest.book.dto;

public record AvailableLanguageResponse(
        String code,
        String nameNative,
        String direction
) {
}
