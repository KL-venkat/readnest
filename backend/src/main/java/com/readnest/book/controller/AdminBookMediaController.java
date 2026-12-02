package com.readnest.book.controller;

import com.readnest.book.dto.BookEditionResponse;
import com.readnest.book.service.BookCatalogService;
import com.readnest.book.service.CoverImageStorageService;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.context.annotation.Profile;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/books/{bookId}/editions/{editionId}/cover")
@PreAuthorize("hasRole('ADMIN')")
@Profile("dev")
@Validated
public class AdminBookMediaController {
    private final BookCatalogService bookCatalogService;
    private final CoverImageStorageService storageService;

    public AdminBookMediaController(
            BookCatalogService bookCatalogService,
            CoverImageStorageService storageService
    ) {
        this.bookCatalogService = bookCatalogService;
        this.storageService = storageService;
    }

    @PostMapping
    public BookEditionResponse uploadCover(
            @PathVariable UUID bookId,
            @PathVariable UUID editionId,
            @RequestPart("file") @NotNull MultipartFile file,
            @AuthenticationPrincipal UserDetails principal
    ) {
        String coverUrl = storageService.store(file);
        return bookCatalogService.updateCoverUrl(bookId, editionId, coverUrl, principal.getUsername());
    }
}
