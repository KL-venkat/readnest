// Purpose: expose administrator CRUD endpoints for books and language editions.
package com.readnest.book.controller;

import com.readnest.book.dto.BookAdminResponse;
import com.readnest.book.dto.BookEditionResponse;
import com.readnest.book.dto.BookEditionWriteRequest;
import com.readnest.book.dto.BookWriteRequest;
import com.readnest.book.dto.EditionStatus;
import com.readnest.book.service.BookCatalogService;
import com.readnest.common.dto.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/books")
@PreAuthorize("hasRole('ADMIN')")
@Validated
public class AdminBookController {
    private final BookCatalogService bookCatalogService;

    public AdminBookController(BookCatalogService bookCatalogService) {
        this.bookCatalogService = bookCatalogService;
    }

    @GetMapping
    public PageResponse<BookAdminResponse> books(
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.range}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.range}")
            @Max(value = 100, message = "{validation.range}") int size,
            @RequestParam(required = false) EditionStatus status,
            @RequestParam(required = false) String language
    ) {
        return PageResponse.from(bookCatalogService.adminBooks(
                status == null ? null : status.name(), language, page, size));
    }

    @GetMapping("/{bookId}")
    public BookAdminResponse book(@PathVariable UUID bookId) {
        return bookCatalogService.adminBook(bookId);
    }

    @PostMapping
    public ResponseEntity<BookAdminResponse> createBook(
            @Valid @RequestBody BookWriteRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        BookAdminResponse created = bookCatalogService.createBook(request, principal.getUsername());
        return ResponseEntity.created(URI.create("/api/admin/books/" + created.id())).body(created);
    }

    @PutMapping("/{bookId}")
    public BookAdminResponse updateBook(
            @PathVariable UUID bookId,
            @Valid @RequestBody BookWriteRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return bookCatalogService.updateBook(bookId, request, principal.getUsername());
    }

    @DeleteMapping("/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBook(@PathVariable UUID bookId, @AuthenticationPrincipal UserDetails principal) {
        bookCatalogService.deleteBook(bookId, principal.getUsername());
    }

    @PostMapping("/{bookId}/editions")
    public ResponseEntity<BookEditionResponse> createEdition(
            @PathVariable UUID bookId,
            @Valid @RequestBody BookEditionWriteRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        BookEditionResponse created = bookCatalogService.createEdition(bookId, request, principal.getUsername());
        return ResponseEntity.created(URI.create(
                "/api/admin/books/" + bookId + "/editions/" + created.id()
        )).body(created);
    }

    @PutMapping("/{bookId}/editions/{editionId}")
    public BookEditionResponse updateEdition(
            @PathVariable UUID bookId,
            @PathVariable UUID editionId,
            @Valid @RequestBody BookEditionWriteRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return bookCatalogService.updateEdition(bookId, editionId, request, principal.getUsername());
    }

    @DeleteMapping("/{bookId}/editions/{editionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEdition(
            @PathVariable UUID bookId,
            @PathVariable UUID editionId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        bookCatalogService.deleteEdition(bookId, editionId, principal.getUsername());
    }
}
