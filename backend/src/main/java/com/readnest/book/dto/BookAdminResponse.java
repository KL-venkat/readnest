// Purpose: expose a book work with its genre codes and language editions.
package com.readnest.book.dto;

import java.util.List;
import java.util.UUID;

public record BookAdminResponse(
        UUID id,
        List<String> genreCodes,
        List<BookEditionResponse> editions
) {
}
