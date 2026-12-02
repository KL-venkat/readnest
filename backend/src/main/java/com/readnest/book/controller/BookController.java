// Purpose: expose the authenticated language-aware book library and search.
package com.readnest.book.controller;

import com.readnest.book.dto.BookSummaryResponse;
import com.readnest.book.dto.BookFiltersResponse;
import com.readnest.book.dto.BookPageResponse;
import com.readnest.book.service.BookReaderService;
import com.readnest.book.service.BookCatalogService;
import com.readnest.common.dto.PageResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api/books")
@Validated
public class BookController {
    private final BookCatalogService bookCatalogService;
    private final BookReaderService bookReaderService;

    public BookController(BookCatalogService bookCatalogService, BookReaderService bookReaderService) {
        this.bookCatalogService = bookCatalogService;
        this.bookReaderService = bookReaderService;
    }

    @GetMapping("/filters")
    public BookFiltersResponse filters(
            @RequestParam(defaultValue = "en") @Size(max = 10, message = "{validation.size}") String lang
    ) {
        return bookReaderService.filters(lang);
    }

    @GetMapping
    public PageResponse<BookSummaryResponse> library(
            @RequestParam(required = false) @Size(max = 10, message = "{validation.size}") String lang,
            @RequestParam(required = false) @Size(max = 40, message = "{validation.size}") String level,
            @RequestParam(required = false) @Size(max = 80, message = "{validation.size}") String genre,
            @RequestParam(required = false) @Size(max = 200, message = "{validation.size}") String q,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.range}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.range}")
            @Max(value = 100, message = "{validation.range}") int size,
            Authentication authentication
    ) {
        return PageResponse.from(bookCatalogService.library(
                lang, level, genre, q, page, size, authentication.getName()
        ));
    }

    @GetMapping("/{bookId}")
    @ResponseStatus(HttpStatus.OK)
    public BookSummaryResponse book(
            @PathVariable UUID bookId,
            @RequestParam(required = false) @Size(max = 10, message = "{validation.size}") String lang,
            Authentication authentication
    ) {
        return bookCatalogService.publicBook(bookId, lang, authentication.getName());
    }

    @GetMapping("/{bookId}/editions")
    public List<BookSummaryResponse> editions(
            @PathVariable UUID bookId,
            Authentication authentication
    ) {
        return bookCatalogService.publicEditions(bookId, authentication.getName());
    }

    @GetMapping("/{bookId}/editions/{editionId}/pages/{pageNumber}")
    public BookPageResponse page(
            @PathVariable UUID bookId,
            @PathVariable UUID editionId,
            @PathVariable @Min(value = 1, message = "{validation.range}") int pageNumber
    ) {
        return bookReaderService.page(bookId, editionId, pageNumber);
    }
}
