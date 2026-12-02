package com.readnest.admin.dto;

public record AdminLanguageResponse(
        String code,
        String nameNative,
        String nameEnglish,
        String direction,
        boolean enabled
) {
}
