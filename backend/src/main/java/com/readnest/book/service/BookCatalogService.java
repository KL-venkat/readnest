// Purpose: manage book works and provide language-aware catalog queries.
package com.readnest.book.service;

import com.readnest.book.dto.BookAdminResponse;
import com.readnest.book.dto.BookEditionResponse;
import com.readnest.book.dto.BookEditionWriteRequest;
import com.readnest.book.dto.BookSummaryResponse;
import com.readnest.book.dto.BookWriteRequest;
import com.readnest.book.dto.EditionStatus;
import com.readnest.book.entity.BookEditionEntity;
import com.readnest.book.entity.BookEntity;
import com.readnest.book.entity.BookGenreEntity;
import com.readnest.book.entity.BookGenreId;
import com.readnest.book.entity.GenreEntity;
import com.readnest.book.mapper.BookMapper;
import com.readnest.book.repository.BookEditionRepository;
import com.readnest.book.repository.BookGenreRepository;
import com.readnest.book.repository.BookRepository;
import com.readnest.book.repository.GenreRepository;
import com.readnest.admin.service.AdminAuditService;
import com.readnest.common.exception.ApiException;
import com.readnest.language.repository.LanguageRepository;
import com.readnest.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class BookCatalogService {
    private final BookRepository bookRepository;
    private final BookEditionRepository editionRepository;
    private final BookGenreRepository bookGenreRepository;
    private final GenreRepository genreRepository;
    private final LanguageRepository languageRepository;
    private final UserRepository userRepository;
    private final BookMapper bookMapper;
    private final AdminAuditService auditService;

    public BookCatalogService(
            BookRepository bookRepository,
            BookEditionRepository editionRepository,
            BookGenreRepository bookGenreRepository,
            GenreRepository genreRepository,
            LanguageRepository languageRepository,
            UserRepository userRepository,
            BookMapper bookMapper,
            AdminAuditService auditService
    ) {
        this.bookRepository = bookRepository;
        this.editionRepository = editionRepository;
        this.bookGenreRepository = bookGenreRepository;
        this.genreRepository = genreRepository;
        this.languageRepository = languageRepository;
        this.userRepository = userRepository;
        this.bookMapper = bookMapper;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Page<BookSummaryResponse> library(
            String requestedLanguage,
            String readingLevel,
            String genreCode,
            String searchTerm,
            int page,
            int size,
            String userEmail
    ) {
        String languageCode = resolveLanguage(requestedLanguage, userEmail);
        String normalizedLevel = normalizeOptional(readingLevel);
        String normalizedGenre = normalizeOptional(genreCode);
        String normalizedSearch = normalizeOptional(searchTerm);
        Page<BookEditionEntity> editions = editionRepository.findLibraryEditions(
                languageCode,
                normalizedLevel,
                normalizedGenre == null ? null : normalizedGenre.toLowerCase(Locale.ROOT),
                normalizedSearch,
                PageRequest.of(page, size)
        );
        List<UUID> bookIds = editions.getContent().stream().map(BookEditionEntity::getBookId).toList();
        if (bookIds.isEmpty()) {
            return editions.map(edition -> bookMapper.toSummaryResponse(edition, List.of(), List.of()));
        }

        var languages = editionRepository.findPublishedLanguages(bookIds);
        var genres = bookGenreRepository.findLocalizedGenreLabels(bookIds, languageCode);
        return editions.map(edition -> bookMapper.toSummaryResponse(edition, languages, genres));
    }

    @Transactional(readOnly = true)
    public BookSummaryResponse publicBook(UUID bookId, String requestedLanguage, String userEmail) {
        String languageCode = resolveLanguage(requestedLanguage, userEmail);
        BookEditionEntity edition = editionRepository.findBestPublishedEdition(bookId, languageCode)
                .orElseThrow(this::bookNotFound);
        List<UUID> bookIds = List.of(bookId);
        return bookMapper.toSummaryResponse(
                edition,
                editionRepository.findPublishedLanguages(bookIds),
                bookGenreRepository.findLocalizedGenreLabels(bookIds, languageCode)
        );
    }

    @Transactional(readOnly = true)
    public List<BookSummaryResponse> publicEditions(UUID bookId, String userEmail) {
        List<BookEditionEntity> editions = editionRepository.findPublishedEditions(bookId);
        if (editions.isEmpty()) {
            throw bookNotFound();
        }
        List<UUID> bookIds = List.of(bookId);
        var languages = editionRepository.findPublishedLanguages(bookIds);
        return editions.stream()
                .map(edition -> bookMapper.toSummaryResponse(
                        edition,
                        languages,
                        bookGenreRepository.findLocalizedGenreLabels(bookIds, edition.getLanguageCode())
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<BookAdminResponse> adminBooks(int page, int size) {
        return adminBooks(null, null, page, size);
    }

    @Transactional(readOnly = true)
    public Page<BookAdminResponse> adminBooks(String status, String languageCode, int page, int size) {
        return bookRepository.findAdminBooks(
                        status,
                        languageCode == null || languageCode.isBlank()
                                ? null : languageCode.trim().toLowerCase(Locale.ROOT),
                        PageRequest.of(page, size)
                )
                .map(this::toAdminResponse);
    }

    @Transactional(readOnly = true)
    public BookAdminResponse adminBook(UUID bookId) {
        return toAdminResponse(requireBook(bookId));
    }

    @Transactional
    public BookAdminResponse createBook(BookWriteRequest request, String actorEmail) {
        BookEntity book = bookRepository.save(new BookEntity());
        replaceGenres(book.getId(), request.genreCodes());
        auditService.record(actorEmail, "BOOK_CREATED", "BOOK", book.getId().toString(),
                java.util.Map.of("genreCodes", request.genreCodes()));
        return toAdminResponse(book);
    }

    @Transactional
    public BookAdminResponse updateBook(UUID bookId, BookWriteRequest request, String actorEmail) {
        BookEntity book = requireBook(bookId);
        replaceGenres(bookId, request.genreCodes());
        auditService.record(actorEmail, "BOOK_UPDATED", "BOOK", bookId.toString(),
                java.util.Map.of("genreCodes", request.genreCodes()));
        return toAdminResponse(book);
    }

    @Transactional
    public void deleteBook(UUID bookId, String actorEmail) {
        bookRepository.delete(requireBook(bookId));
        auditService.record(actorEmail, "BOOK_DELETED", "BOOK", bookId.toString(), java.util.Map.of());
    }

    @Transactional
    public BookEditionResponse createEdition(UUID bookId, BookEditionWriteRequest request, String actorEmail) {
        requireBook(bookId);
        requireEnabledLanguage(request.languageCode());
        BookEditionEntity edition = new BookEditionEntity();
        edition.setBookId(bookId);
        edition.setStatus(EditionStatus.DRAFT.name());
        applyEditionRequest(edition, request);
        edition = editionRepository.saveAndFlush(edition);
        auditService.record(actorEmail, "BOOK_EDITION_CREATED", "BOOK_EDITION", edition.getId().toString(),
                java.util.Map.of("bookId", bookId.toString(), "languageCode", edition.getLanguageCode(),
                        "status", edition.getStatus()));
        return bookMapper.toEditionResponse(edition);
    }

    @Transactional
    public BookEditionResponse updateEdition(
            UUID bookId,
            UUID editionId,
            BookEditionWriteRequest request,
            String actorEmail
    ) {
        requireBook(bookId);
        BookEditionEntity edition = editionRepository.findById(editionId)
                .filter(existing -> existing.getBookId().equals(bookId))
                .orElseThrow(this::editionNotFound);
        requireEnabledLanguage(request.languageCode());
        applyEditionRequest(edition, request);
        edition = editionRepository.saveAndFlush(edition);
        auditService.record(actorEmail, "BOOK_EDITION_UPDATED", "BOOK_EDITION", editionId.toString(),
                java.util.Map.of("bookId", bookId.toString(), "languageCode", edition.getLanguageCode(),
                        "status", edition.getStatus()));
        return bookMapper.toEditionResponse(edition);
    }

    @Transactional
    public void deleteEdition(UUID bookId, UUID editionId, String actorEmail) {
        requireBook(bookId);
        BookEditionEntity edition = editionRepository.findById(editionId)
                .filter(existing -> existing.getBookId().equals(bookId))
                .orElseThrow(this::editionNotFound);
        editionRepository.delete(edition);
        auditService.record(actorEmail, "BOOK_EDITION_DELETED", "BOOK_EDITION", editionId.toString(),
                java.util.Map.of("bookId", bookId.toString()));
    }

    @Transactional
    public BookEditionResponse updateCoverUrl(
            UUID bookId,
            UUID editionId,
            String coverUrl,
            String actorEmail
    ) {
        requireBook(bookId);
        BookEditionEntity edition = editionRepository.findById(editionId)
                .filter(existing -> existing.getBookId().equals(bookId))
                .orElseThrow(this::editionNotFound);
        edition.setCoverUrl(coverUrl);
        edition = editionRepository.saveAndFlush(edition);
        auditService.record(actorEmail, "BOOK_COVER_UPLOADED", "BOOK_EDITION", editionId.toString(),
                java.util.Map.of("bookId", bookId.toString()));
        return bookMapper.toEditionResponse(edition);
    }

    private String resolveLanguage(String requestedLanguage, String userEmail) {
        String languageCode = normalizeOptional(requestedLanguage);
        boolean explicitlyRequested = languageCode != null;
        if (languageCode == null && userEmail != null) {
            languageCode = userRepository.findByEmailIgnoreCase(userEmail)
                    .map(user -> user.getPreferredLanguageCode())
                    .orElse("en");
        }
        if (languageCode == null) {
            languageCode = "en";
        }
        languageCode = languageCode.toLowerCase(Locale.ROOT);
        if (!languageRepository.existsByCodeAndEnabledTrue(languageCode)) {
            if (explicitlyRequested) {
                throw new ApiException(
                        "LANGUAGE_NOT_SUPPORTED",
                        "book.language_not_supported",
                        HttpStatus.BAD_REQUEST
                );
            }
            languageCode = "en";
            requireEnabledLanguage(languageCode);
        }
        return languageCode;
    }

    private void requireEnabledLanguage(String languageCode) {
        if (!languageRepository.existsByCodeAndEnabledTrue(languageCode)) {
            throw new ApiException(
                    "LANGUAGE_NOT_SUPPORTED",
                    "book.language_not_supported",
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    private BookEntity requireBook(UUID bookId) {
        return bookRepository.findById(bookId).orElseThrow(this::bookNotFound);
    }

    private void replaceGenres(UUID bookId, List<String> genreCodes) {
        List<String> normalizedCodes = genreCodes.stream()
                .map(code -> code.toLowerCase(Locale.ROOT))
                .distinct()
                .toList();
        List<GenreEntity> genres = genreRepository.findAllByCodeIn(normalizedCodes);
        if (genres.size() != normalizedCodes.size()) {
            throw new ApiException(
                    "GENRE_NOT_FOUND",
                    "book.genre_not_found",
                    HttpStatus.BAD_REQUEST
            );
        }
        bookGenreRepository.deleteAllForBook(bookId);
        List<BookGenreEntity> associations = genres.stream()
                .map(genre -> {
                    BookGenreEntity association = new BookGenreEntity();
                    BookGenreId id = new BookGenreId();
                    id.setBookId(bookId);
                    id.setGenreId(genre.getId());
                    association.setId(id);
                    return association;
                })
                .toList();
        bookGenreRepository.saveAll(associations);
    }

    private BookAdminResponse toAdminResponse(BookEntity book) {
        return bookMapper.toAdminResponse(
                book,
                bookGenreRepository.findGenreCodesByBookId(book.getId()),
                editionRepository.findAllByBookIdOrderByLanguageCode(book.getId())
        );
    }

    private void applyEditionRequest(BookEditionEntity edition, BookEditionWriteRequest request) {
        edition.setLanguageCode(request.languageCode().toLowerCase(Locale.ROOT));
        edition.setTitle(request.title().trim());
        edition.setDescription(request.description() == null ? "" : request.description().trim());
        edition.setCoverUrl(normalizeOptional(request.coverUrl()));
        edition.setReadingLevel(normalizeOptional(request.readingLevel()));
        edition.setPageCount(request.pageCount());
        edition.setLicense(request.license().trim());
        edition.setSourceUrl(request.sourceUrl().trim());
        if (request.status() != null) {
            edition.setStatus(request.status().name());
        }
    }

    private String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private ApiException bookNotFound() {
        return new ApiException("BOOK_NOT_FOUND", "book.not_found", HttpStatus.NOT_FOUND);
    }

    private ApiException editionNotFound() {
        return new ApiException("BOOK_EDITION_NOT_FOUND", "book.edition_not_found", HttpStatus.NOT_FOUND);
    }
}
