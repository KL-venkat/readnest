// Purpose: query book editions for administration and language-aware library search.
package com.readnest.book.repository;

import com.readnest.book.entity.BookEditionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookEditionRepository extends JpaRepository<BookEditionEntity, UUID> {
    List<BookEditionEntity> findAllByBookIdOrderByLanguageCode(UUID bookId);

    @Query(value = """
            SELECT edition.*
            FROM book_edition edition
            JOIN language ON language.code = edition.language_code AND language.enabled = TRUE
            WHERE edition.book_id = :bookId AND edition.status = 'PUBLISHED'
            ORDER BY edition.language_code
            """, nativeQuery = true)
    List<BookEditionEntity> findPublishedEditions(@Param("bookId") UUID bookId);

    @Query(value = """
            WITH ranked AS (
                SELECT edition.id,
                       ROW_NUMBER() OVER (
                           PARTITION BY edition.book_id
                           ORDER BY CASE
                               WHEN edition.language_code = :requestedLanguage THEN 0
                               WHEN edition.language_code = 'en' THEN 1
                               ELSE 2
                           END, edition.language_code
                       ) AS edition_rank
                FROM book_edition edition
                WHERE edition.status = 'PUBLISHED'
                  AND EXISTS (
                      SELECT 1
                      FROM language enabled_language
                      WHERE enabled_language.code = edition.language_code
                        AND enabled_language.enabled = TRUE
                  )
                  AND (:readingLevel IS NULL OR edition.reading_level = :readingLevel)
                  AND (:genreCode IS NULL OR EXISTS (
                      SELECT 1
                      FROM book_genre association
                      JOIN genre ON genre.id = association.genre_id
                      WHERE association.book_id = edition.book_id
                        AND genre.code = :genreCode
                  ))
                  AND (:searchTerm IS NULL OR edition.search_vector
                      @@ PLAINTO_TSQUERY(READNEST_TEXT_CONFIG(edition.language_code), :searchTerm))
            )
            SELECT edition.*
            FROM book_edition edition
            JOIN ranked ON ranked.id = edition.id
            WHERE ranked.edition_rank = 1
            ORDER BY edition.title, edition.id
            """, countQuery = """
            SELECT COUNT(DISTINCT edition.book_id)
            FROM book_edition edition
            WHERE edition.status = 'PUBLISHED'
              AND EXISTS (
                  SELECT 1
                  FROM language enabled_language
                  WHERE enabled_language.code = edition.language_code
                    AND enabled_language.enabled = TRUE
              )
              AND (:readingLevel IS NULL OR edition.reading_level = :readingLevel)
              AND (:genreCode IS NULL OR EXISTS (
                  SELECT 1
                  FROM book_genre association
                  JOIN genre ON genre.id = association.genre_id
                  WHERE association.book_id = edition.book_id
                    AND genre.code = :genreCode
              ))
              AND (:searchTerm IS NULL OR edition.search_vector
                  @@ PLAINTO_TSQUERY(READNEST_TEXT_CONFIG(edition.language_code), :searchTerm))
            """, nativeQuery = true)
    Page<BookEditionEntity> findLibraryEditions(
            @Param("requestedLanguage") String requestedLanguage,
            @Param("readingLevel") String readingLevel,
            @Param("genreCode") String genreCode,
            @Param("searchTerm") String searchTerm,
            Pageable pageable
    );

    @Query(value = """
            SELECT edition.*
            FROM book_edition edition
            WHERE edition.book_id = :bookId
              AND edition.status = 'PUBLISHED'
              AND EXISTS (
                  SELECT 1
                  FROM language enabled_language
                  WHERE enabled_language.code = edition.language_code
                    AND enabled_language.enabled = TRUE
              )
            ORDER BY CASE
                WHEN edition.language_code = :requestedLanguage THEN 0
                WHEN edition.language_code = 'en' THEN 1
                ELSE 2
            END, edition.language_code
            LIMIT 1
            """, nativeQuery = true)
    Optional<BookEditionEntity> findBestPublishedEdition(
            @Param("bookId") UUID bookId,
            @Param("requestedLanguage") String requestedLanguage
    );

    @Query(value = """
            SELECT DISTINCT edition.book_id AS "bookId",
                            language.code AS code,
                            language.name_native AS "nameNative",
                            language.direction AS direction
            FROM book_edition edition
            JOIN language ON language.code = edition.language_code
            WHERE edition.status = 'PUBLISHED'
              AND language.enabled = TRUE
              AND edition.book_id IN (:bookIds)
            ORDER BY edition.book_id, language.code
            """, nativeQuery = true)
    List<AvailableLanguageProjection> findPublishedLanguages(@Param("bookIds") List<UUID> bookIds);

    interface AvailableLanguageProjection {
        UUID getBookId();

        String getCode();

        String getNameNative();

        String getDirection();
    }
}
