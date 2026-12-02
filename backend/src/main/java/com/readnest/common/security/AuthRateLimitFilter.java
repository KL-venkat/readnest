// Purpose: apply a bounded per-client request limit to authentication endpoints.
package com.readnest.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.readnest.common.dto.ApiErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.LocaleResolver;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AuthRateLimitFilter extends OncePerRequestFilter {
    private static final int REQUEST_LIMIT = 20;
    private static final long WINDOW_MILLIS = 60_000;
    private static final long STALE_MILLIS = 10 * 60_000;

    private final ConcurrentHashMap<String, RequestWindow> windows = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;
    private final MessageSource messageSource;
    private final LocaleResolver localeResolver;

    public AuthRateLimitFilter(
            ObjectMapper objectMapper,
            MessageSource messageSource,
            LocaleResolver localeResolver
    ) {
        this.objectMapper = objectMapper;
        this.messageSource = messageSource;
        this.localeResolver = localeResolver;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (!isLimitedEndpoint(request.getRequestURI())) {
            filterChain.doFilter(request, response);
            return;
        }

        long now = System.currentTimeMillis();
        RequestWindow window = windows.computeIfAbsent(request.getRemoteAddr(), ignored -> new RequestWindow(now));
        if (!window.acquire(now)) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            objectMapper.writeValue(response.getOutputStream(), new ApiErrorResponse(
                    Instant.now(),
                    "RATE_LIMITED",
                    messageSource.getMessage(
                            "error.rate_limited",
                            null,
                            localeResolver.resolveLocale(request)
                    ),
                    request.getRequestURI(),
                    Map.of()
            ));
            return;
        }

        filterChain.doFilter(request, response);
    }

    @Scheduled(fixedDelay = 300_000)
    void removeStaleWindows() {
        long cutoff = System.currentTimeMillis() - STALE_MILLIS;
        windows.entrySet().removeIf(entry -> entry.getValue().lastSeenAt < cutoff);
    }

    private boolean isLimitedEndpoint(String path) {
        return path.equals("/api/auth/login")
                || path.equals("/api/auth/register")
                || path.equals("/api/auth/refresh");
    }

    private static final class RequestWindow {
        private long windowStartedAt;
        private volatile long lastSeenAt;
        private int requestCount;

        private RequestWindow(long now) {
            windowStartedAt = now;
            lastSeenAt = now;
        }

        private synchronized boolean acquire(long now) {
            lastSeenAt = now;
            if (now - windowStartedAt >= WINDOW_MILLIS) {
                windowStartedAt = now;
                requestCount = 0;
            }
            if (requestCount >= REQUEST_LIMIT) {
                return false;
            }
            requestCount++;
            return true;
        }
    }
}
