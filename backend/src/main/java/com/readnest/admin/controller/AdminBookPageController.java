package com.readnest.admin.controller;

import com.readnest.admin.dto.BookPageAdminResponse;
import com.readnest.admin.dto.BookPageWriteRequest;
import com.readnest.admin.dto.PageImportRequest;
import com.readnest.admin.dto.PageImportResultResponse;
import com.readnest.admin.dto.ReorderBookPagesRequest;
import com.readnest.admin.service.AdminBookPageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/books/{bookId}/editions/{editionId}/pages")
@PreAuthorize("hasRole('ADMIN')")
public class AdminBookPageController {
    private final AdminBookPageService pageService;

    public AdminBookPageController(AdminBookPageService pageService) {
        this.pageService = pageService;
    }

    @GetMapping
    public List<BookPageAdminResponse> pages(
            @PathVariable UUID bookId,
            @PathVariable UUID editionId
    ) {
        return pageService.list(bookId, editionId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookPageAdminResponse create(
            @PathVariable UUID bookId,
            @PathVariable UUID editionId,
            @Valid @RequestBody BookPageWriteRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return pageService.create(bookId, editionId, request, principal.getUsername());
    }

    @PutMapping("/{pageId}")
    public BookPageAdminResponse update(
            @PathVariable UUID bookId,
            @PathVariable UUID editionId,
            @PathVariable UUID pageId,
            @Valid @RequestBody BookPageWriteRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return pageService.update(bookId, editionId, pageId, request, principal.getUsername());
    }

    @DeleteMapping("/{pageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable UUID bookId,
            @PathVariable UUID editionId,
            @PathVariable UUID pageId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        pageService.delete(bookId, editionId, pageId, principal.getUsername());
    }

    @PutMapping("/reorder")
    public List<BookPageAdminResponse> reorder(
            @PathVariable UUID bookId,
            @PathVariable UUID editionId,
            @Valid @RequestBody ReorderBookPagesRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return pageService.reorder(bookId, editionId, request.pageIds(), principal.getUsername());
    }

    @PostMapping("/import/preview")
    public PageImportResultResponse previewImport(
            @PathVariable UUID bookId,
            @PathVariable UUID editionId,
            @Valid @RequestBody PageImportRequest request
    ) {
        return pageService.previewImport(bookId, editionId, request);
    }

    @PostMapping("/import")
    public PageImportResultResponse importPages(
            @PathVariable UUID bookId,
            @PathVariable UUID editionId,
            @Valid @RequestBody PageImportRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return pageService.importPages(bookId, editionId, request, principal.getUsername());
    }
}
