package com.readnest.book.service;

import com.readnest.book.dto.DictionaryLookupResponse;
import com.readnest.common.exception.ApiException;
import com.readnest.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class DictionaryService {
    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;

    public DictionaryService(JdbcTemplate jdbcTemplate, UserRepository userRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public DictionaryLookupResponse lookup(String word, String languageCode, String email) {
        String normalizedWord = word.trim().toLowerCase(Locale.ROOT);
        String normalizedLanguage = languageCode.toLowerCase(Locale.ROOT);
        userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException("UNAUTHENTICATED", "error.unauthenticated", HttpStatus.UNAUTHORIZED));
        List<DictionaryLookupResponse> entries = jdbcTemplate.query("""
                SELECT word, language_code, definition
                FROM dictionary_entry
                WHERE language_code = ? AND LOWER(word) = ?
                """, (row, index) -> new DictionaryLookupResponse(
                row.getString("word"), row.getString("language_code"), row.getString("definition")
        ), normalizedLanguage, normalizedWord);
        if (entries.isEmpty()) {
            throw new ApiException("DICTIONARY_ENTRY_NOT_FOUND", "error.not_found", HttpStatus.NOT_FOUND);
        }
        return entries.getFirst();
    }
}
