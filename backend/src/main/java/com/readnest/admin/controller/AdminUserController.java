package com.readnest.admin.controller;

import com.readnest.admin.dto.AdminPasswordResetRequest;
import com.readnest.admin.dto.AdminUserCreateRequest;
import com.readnest.admin.dto.AdminUserResponse;
import com.readnest.admin.dto.AdminUserRoleRequest;
import com.readnest.admin.dto.AdminUserStatusRequest;
import com.readnest.admin.service.AdminUserService;
import com.readnest.common.dto.PageResponse;
import com.readnest.common.security.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@Validated
public class AdminUserController {
    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public PageResponse<AdminUserResponse> users(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.range}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.range}")
            @Max(value = 100, message = "{validation.range}") int size
    ) {
        return adminUserService.list(search, role, enabled, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminUserResponse create(
            @Valid @RequestBody AdminUserCreateRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return adminUserService.create(request, principal.getUsername());
    }

    @PutMapping("/{userId}/status")
    public AdminUserResponse setStatus(
            @PathVariable UUID userId,
            @Valid @RequestBody AdminUserStatusRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return adminUserService.setEnabled(userId, request.enabled(), principal.getUsername());
    }

    @PutMapping("/{userId}/role")
    public AdminUserResponse setRole(
            @PathVariable UUID userId,
            @Valid @RequestBody AdminUserRoleRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return adminUserService.setRole(userId, request.role(), principal.getUsername());
    }

    @PostMapping("/{userId}/password-reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(
            @PathVariable UUID userId,
            @Valid @RequestBody AdminPasswordResetRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        adminUserService.resetPassword(userId, request, principal.getUsername());
    }
}
