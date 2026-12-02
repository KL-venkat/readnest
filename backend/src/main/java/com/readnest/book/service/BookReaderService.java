package com.readnest.book.service;

import com.readnest.book.dto.AvailableLanguageResponse;
import com.readnest.book.dto.BookFiltersResponse;
import com.readnest.book.dto.BookGenreResponse;
import com.readnest.book.dto.BookPageResponse;
import com.readnest.common.exception.ApiException;
import com.readnest.language.repository.LanguageRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class BookReaderService {
    private final JdbcTemplate jdbcTemplate;
    private final LanguageRepository languageRepository;

    public BookReaderService(JdbcTemplate jdbcTemplate, LanguageRepository languageRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.languageRepository = languageRepository;
    }

    @Transactional(readOnly = true)
    public BookFiltersResponse filters(String requestedLanguage) {
        String languageCode = requestedLanguage.toLowerCase(Locale.ROOT);
        if (!languageRepository.existsByCodeAndEnabledTrue(languageCode)) {
            throw new ApiException("LANGUAGE_NOT_SUPPORTED", "book.language_not_supported", HttpStatus.BAD_REQUEST);
        }
        List<AvailableLanguageResponse> languages = jdbcTemplate.query("""
                SELECT code, name_native, direction
                FROM language
                WHERE enabled = TRUE
                ORDER BY code
                """, (row, index) -> new AvailableLanguageResponse(
                row.getString("code"), row.getString("name_native"), row.getString("direction")
        ));
        List<String> levels = jdbcTemplate.query("""
                SELECT DISTINCT reading_level
                FROM book_edition
                WHERE status = 'PUBLISHED' AND reading_level IS NOT NULL AND reading_level <> ''
                ORDER BY reading_level
                """, (row, index) -> row.getString(1));
        List<BookGenreResponse> genres = jdbcTemplate.query("""
                SELECT genre.code,
                       COALESCE(requested.name, english.name, genre.code) AS name
                FROM genre
                LEFT JOIN genre_translation requested
                  ON requested.genre_id = genre.id AND requested.language_code = ?
                LEFT JOIN genre_translation english
                  ON english.genre_id = genre.id AND english.language_code = 'en'
                WHERE EXISTS (
                    SELECT 1 FROM book_genre association
                    JOIN book_edition edition ON edition.book_id = association.book_id
                    WHERE association.genre_id = genre.id AND edition.status = 'PUBLISHED'
                )
                ORDER BY name
                """, (row, index) -> new BookGenreResponse(row.getString("code"), row.getString("name")), languageCode);
        return new BookFiltersResponse(languages, levels, genres);
    }

    @Transactional(readOnly = true)
    public BookPageResponse page(UUID bookId, UUID editionId, int pageNumber) {
        List<BookPageResponse> pages = jdbcTemplate.query("""
                SELECT page.edition_id, edition.book_id, edition.language_code,
                       language.direction, edition.page_count, page.page_number,
                       page.text_content, page.image_url, page.audio_url
                FROM book_page page
                JOIN book_edition edition ON edition.id = page.edition_id
                JOIN language ON language.code = edition.language_code AND language.enabled = TRUE
                WHERE edition.book_id = ? AND edition.id = ?
                  AND edition.status = 'PUBLISHED' AND page.page_number = ?
                """, (row, index) -> new BookPageResponse(
                row.getObject("book_id", UUID.class),
                row.getObject("edition_id", UUID.class),
                row.getString("language_code"),
                row.getString("direction"),
                row.getInt("page_number"),
                row.getInt("page_count"),
                row.getString("text_content"),
                row.getString("image_url"),
                row.getString("audio_url")
        ), bookId, editionId, pageNumber);
        if (pages.isEmpty()) {
            throw new ApiException("BOOK_PAGE_NOT_FOUND", "error.not_found", HttpStatus.NOT_FOUND);
        }
        return pages.getFirst();
    }
}
