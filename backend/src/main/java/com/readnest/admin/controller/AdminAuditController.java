package com.readnest.admin.controller;

import com.readnest.admin.dto.AdminAuditLogResponse;
import com.readnest.admin.service.AdminAuditService;
import com.readnest.common.dto.PageResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/audit-log")
@PreAuthorize("hasRole('ADMIN')")
@Validated
public class AdminAuditController {
    private final AdminAuditService auditService;

    public AdminAuditController(AdminAuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    public PageResponse<AdminAuditLogResponse> entries(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.range}") int page,
            @RequestParam(defaultValue = "50") @Min(value = 1, message = "{validation.range}")
            @Max(value = 100, message = "{validation.range}") int size
    ) {
        return auditService.list(search, page, size);
    }
}
