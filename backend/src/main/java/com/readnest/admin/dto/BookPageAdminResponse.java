package com.readnest.admin.dto;

import java.util.UUID;

public record BookPageAdminResponse(
        UUID id,
        int pageNumber,
        String textContent,
        String imageUrl,
        String audioUrl
) {
}
