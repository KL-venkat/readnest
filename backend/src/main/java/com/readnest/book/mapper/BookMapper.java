// Purpose: map catalog entities and projections into API response records.
package com.readnest.book.mapper;

import com.readnest.book.dto.AvailableLanguageResponse;
import com.readnest.book.dto.BookAdminResponse;
import com.readnest.book.dto.BookEditionResponse;
import com.readnest.book.dto.BookGenreResponse;
import com.readnest.book.dto.BookSummaryResponse;
import com.readnest.book.dto.EditionStatus;
import com.readnest.book.entity.BookEditionEntity;
import com.readnest.book.entity.BookEntity;
import com.readnest.book.repository.BookEditionRepository;
import com.readnest.book.repository.BookGenreRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class BookMapper {
    public BookEditionResponse toEditionResponse(BookEditionEntity edition) {
        return new BookEditionResponse(
                edition.getId(),
                edition.getBookId(),
                edition.getLanguageCode(),
                edition.getTitle(),
                edition.getDescription(),
                edition.getCoverUrl(),
                edition.getReadingLevel(),
                edition.getPageCount(),
                edition.getLicense(),
                edition.getSourceUrl(),
                EditionStatus.valueOf(edition.getStatus())
        );
    }

    public BookAdminResponse toAdminResponse(
            BookEntity book,
            List<String> genreCodes,
            List<BookEditionEntity> editions
    ) {
        return new BookAdminResponse(
                book.getId(),
                List.copyOf(genreCodes),
                editions.stream().map(this::toEditionResponse).toList()
        );
    }

    public BookSummaryResponse toSummaryResponse(
            BookEditionEntity edition,
            List<BookEditionRepository.AvailableLanguageProjection> languages,
            List<BookGenreRepository.GenreLabelProjection> genres
    ) {
        UUID bookId = edition.getBookId();
        return new BookSummaryResponse(
                bookId,
                edition.getId(),
                edition.getLanguageCode(),
                edition.getTitle(),
                edition.getDescription(),
                edition.getCoverUrl(),
                edition.getReadingLevel(),
                edition.getPageCount(),
                edition.getLicense(),
                edition.getSourceUrl(),
                languages.stream()
                        .filter(language -> language.getBookId().equals(bookId))
                        .map(language -> new AvailableLanguageResponse(
                                language.getCode(),
                                language.getNameNative(),
                                language.getDirection()
                        ))
                        .toList(),
                genres.stream()
                        .filter(genre -> genre.getBookId().equals(bookId))
                        .map(genre -> new BookGenreResponse(genre.getCode(), genre.getName()))
                        .toList()
        );
    }
}
