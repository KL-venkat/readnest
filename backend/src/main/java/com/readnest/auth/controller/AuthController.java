// Purpose: expose registration, login, refresh, logout, and current-profile endpoints.
package com.readnest.auth.controller;

import com.readnest.auth.dto.AuthResponse;
import com.readnest.auth.dto.LoginRequest;
import com.readnest.auth.dto.PreferredLanguageRequest;
import com.readnest.auth.dto.RefreshRequest;
import com.readnest.auth.dto.RegisterRequest;
import com.readnest.auth.dto.UserProfileResponse;
import com.readnest.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request);
    }

    @PostMapping("/logout")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> logout(
            @Valid @RequestBody RefreshRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        authService.logout(request, principal.getUsername());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public UserProfileResponse profile(@AuthenticationPrincipal UserDetails principal) {
        return authService.profile(principal.getUsername());
    }

    @PutMapping("/preferred-language")
    @PreAuthorize("isAuthenticated()")
    public UserProfileResponse updatePreferredLanguage(
            @Valid @RequestBody PreferredLanguageRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return authService.updatePreferredLanguage(principal.getUsername(), request);
    }
}
