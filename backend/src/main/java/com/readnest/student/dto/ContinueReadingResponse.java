package com.readnest.student.dto;

import com.readnest.book.dto.BookSummaryResponse;

public record ContinueReadingResponse(
        BookSummaryResponse book,
        int lastPage
) {
}
