// Purpose: manage genre associations and localized genre labels for book works.
package com.readnest.book.repository;

import com.readnest.book.entity.BookGenreEntity;
import com.readnest.book.entity.BookGenreId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface BookGenreRepository extends JpaRepository<BookGenreEntity, BookGenreId> {
    @Modifying
    @Query("delete from BookGenreEntity association where association.id.bookId = :bookId")
    void deleteAllForBook(@Param("bookId") UUID bookId);

    @Query("""
            select genre.code
            from BookGenreEntity association, GenreEntity genre
            where association.id.bookId = :bookId
              and association.id.genreId = genre.id
            order by genre.code
            """)
    List<String> findGenreCodesByBookId(@Param("bookId") UUID bookId);

    @Query(value = """
            SELECT association.book_id AS "bookId",
                   genre.code AS code,
                   COALESCE(requested.name, english.name, genre.code) AS name
            FROM book_genre association
            JOIN genre ON genre.id = association.genre_id
            LEFT JOIN genre_translation requested
              ON requested.genre_id = genre.id AND requested.language_code = :languageCode
            LEFT JOIN genre_translation english
              ON english.genre_id = genre.id AND english.language_code = 'en'
            WHERE association.book_id IN (:bookIds)
            ORDER BY association.book_id, genre.code
            """, nativeQuery = true)
    List<GenreLabelProjection> findLocalizedGenreLabels(
            @Param("bookIds") List<UUID> bookIds,
            @Param("languageCode") String languageCode
    );

    interface GenreLabelProjection {
        UUID getBookId();

        String getCode();

        String getName();
    }
}
