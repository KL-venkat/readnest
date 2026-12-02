// Purpose: configure message bundles and profile-aware request locale resolution.
package com.readnest.common.config;

import com.readnest.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.LocaleResolver;

import java.util.List;
import java.util.Locale;

@Configuration
public class LocaleConfiguration {
    private static final List<Locale> SUPPORTED_LOCALES = List.of(
            Locale.ENGLISH,
            Locale.forLanguageTag("hi"),
            Locale.forLanguageTag("es"),
            Locale.FRENCH,
            Locale.forLanguageTag("ar"),
            Locale.forLanguageTag("ta")
    );

    @Bean
    MessageSource messageSource() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/messages");
        source.setDefaultEncoding("UTF-8");
        source.setFallbackToSystemLocale(false);
        return source;
    }

    @Bean
    LocaleResolver localeResolver(UserRepository userRepository) {
        return new LocaleResolver() {
            @Override
            public Locale resolveLocale(HttpServletRequest request) {
                Locale headerLocale = localeFromHeader(request);
                if (headerLocale != null) {
                    return headerLocale;
                }

                String preferredLanguage = preferredLanguageFromUser(userRepository);
                return localeForLanguage(preferredLanguage).orElse(Locale.ENGLISH);
            }

            @Override
            public void setLocale(
                    HttpServletRequest request,
                    HttpServletResponse response,
                    Locale locale
            ) {
                throw new UnsupportedOperationException("Request locale is resolved from the request and profile.");
            }
        };
    }

    private Locale localeFromHeader(HttpServletRequest request) {
        String acceptLanguage = request.getHeader("Accept-Language");
        if (acceptLanguage == null || acceptLanguage.isBlank()) {
            return null;
        }
        try {
            return Locale.lookup(Locale.LanguageRange.parse(acceptLanguage), SUPPORTED_LOCALES);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private String preferredLanguageFromUser(UserRepository userRepository) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getName().equals("anonymousUser")) {
            return "en";
        }
        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .map(user -> user.getPreferredLanguageCode())
                .orElse("en");
    }

    private java.util.Optional<Locale> localeForLanguage(String languageCode) {
        return SUPPORTED_LOCALES.stream()
                .filter(locale -> locale.getLanguage().equalsIgnoreCase(languageCode))
                .findFirst();
    }
}
