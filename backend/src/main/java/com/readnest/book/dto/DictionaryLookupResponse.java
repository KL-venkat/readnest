package com.readnest.book.dto;

public record DictionaryLookupResponse(
        String word,
        String languageCode,
        String definition
) {
}
