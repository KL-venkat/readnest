package com.readnest.admin.service;

import com.readnest.admin.dto.AdminLanguageResponse;
import com.readnest.admin.dto.AdminLanguageUpdateRequest;
import com.readnest.common.exception.ApiException;
import com.readnest.language.entity.LanguageEntity;
import com.readnest.language.repository.LanguageRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AdminLanguageService {
    private final LanguageRepository languageRepository;
    private final AdminAuditService auditService;

    public AdminLanguageService(LanguageRepository languageRepository, AdminAuditService auditService) {
        this.languageRepository = languageRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<AdminLanguageResponse> list() {
        return languageRepository.findAll().stream()
                .sorted((first, second) -> first.getCode().compareTo(second.getCode()))
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public AdminLanguageResponse update(String code, AdminLanguageUpdateRequest request, String actorEmail) {
        String normalizedCode = code.toLowerCase(Locale.ROOT);
        LanguageEntity language = languageRepository.findById(normalizedCode).orElseThrow(() ->
                new ApiException("ADMIN_LANGUAGE_NOT_FOUND", "admin.language.not_found", HttpStatus.NOT_FOUND));
        String direction = request.direction().toUpperCase(Locale.ROOT);
        boolean changed = language.isEnabled() != request.enabled() || !language.getDirection().equals(direction);
        if (changed) {
            language.setEnabled(request.enabled());
            language.setDirection(direction);
            language = languageRepository.save(language);
            auditService.record(actorEmail, "LANGUAGE_UPDATED", "LANGUAGE", normalizedCode,
                    Map.of("enabled", language.isEnabled(), "direction", direction));
        }
        return toResponse(language);
    }

    private AdminLanguageResponse toResponse(LanguageEntity language) {
        return new AdminLanguageResponse(
                language.getCode(),
                language.getNameNative(),
                language.getNameEnglish(),
                language.getDirection(),
                language.isEnabled()
        );
    }
}
