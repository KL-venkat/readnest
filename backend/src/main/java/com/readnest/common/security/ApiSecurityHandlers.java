// Purpose: return localized, stable JSON errors for security rejections.
package com.readnest.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.readnest.common.dto.ApiErrorResponse;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.MessageSource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.LocaleResolver;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;

public class ApiSecurityHandlers implements AuthenticationEntryPoint, AccessDeniedHandler {
    private final ObjectMapper objectMapper;
    private final MessageSource messageSource;
    private final LocaleResolver localeResolver;

    public ApiSecurityHandlers(
            ObjectMapper objectMapper,
            MessageSource messageSource,
            LocaleResolver localeResolver
    ) {
        this.objectMapper = objectMapper;
        this.messageSource = messageSource;
        this.localeResolver = localeResolver;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception
    ) throws IOException, ServletException {
        writeError(response, request, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHENTICATED", "error.unauthenticated");
    }

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException exception
    ) throws IOException, ServletException {
        writeError(response, request, HttpServletResponse.SC_FORBIDDEN, "FORBIDDEN", "error.forbidden");
    }

    private void writeError(
            HttpServletResponse response,
            HttpServletRequest request,
            int status,
            String code,
            String messageKey
    ) throws IOException {
        var locale = localeResolver.resolveLocale(request);
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), new ApiErrorResponse(
                Instant.now(),
                code,
                messageSource.getMessage(messageKey, null, locale),
                request.getRequestURI(),
                Map.of()
        ));
    }
}
