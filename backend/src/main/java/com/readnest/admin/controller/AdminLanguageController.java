package com.readnest.admin.controller;

import com.readnest.admin.dto.AdminLanguageResponse;
import com.readnest.admin.dto.AdminLanguageUpdateRequest;
import com.readnest.admin.service.AdminLanguageService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/languages")
@PreAuthorize("hasRole('ADMIN')")
public class AdminLanguageController {
    private final AdminLanguageService languageService;

    public AdminLanguageController(AdminLanguageService languageService) {
        this.languageService = languageService;
    }

    @GetMapping
    public List<AdminLanguageResponse> languages() {
        return languageService.list();
    }

    @PutMapping("/{code}")
    public AdminLanguageResponse update(
            @PathVariable String code,
            @Valid @RequestBody AdminLanguageUpdateRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return languageService.update(code, request, principal.getUsername());
    }
}
