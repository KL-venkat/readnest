package com.readnest.admin.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.readnest.admin.dto.BookPageAdminResponse;
import com.readnest.admin.dto.BookPageWriteRequest;
import com.readnest.admin.dto.PageImportErrorResponse;
import com.readnest.admin.dto.PageImportFormat;
import com.readnest.admin.dto.PageImportRequest;
import com.readnest.admin.dto.PageImportResultResponse;
import com.readnest.common.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class AdminBookPageService {
    private static final int MAX_ROWS = 10000;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final AdminAuditService auditService;

    public AdminBookPageService(
            JdbcTemplate jdbcTemplate,
            ObjectMapper objectMapper,
            AdminAuditService auditService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<BookPageAdminResponse> list(UUID bookId, UUID editionId) {
        requireEdition(bookId, editionId);
        return jdbcTemplate.query("""
                SELECT id, page_number, text_content, image_url, audio_url
                FROM book_page
                WHERE edition_id = ?
                ORDER BY page_number
                """, this::mapPage, editionId);
    }

    @Transactional
    public BookPageAdminResponse create(
            UUID bookId,
            UUID editionId,
            BookPageWriteRequest request,
            String actorEmail
    ) {
        int currentPageCount = requireEdition(bookId, editionId);
        validatePageContent(request.textContent(), request.imageUrl());
        if (request.pageNumber() != currentPageCount + 1) {
            throw new ApiException("ADMIN_PAGE_ORDER_INVALID", "admin.pages.append_only", HttpStatus.BAD_REQUEST);
        }
        UUID pageId = jdbcTemplate.queryForObject("""
                INSERT INTO book_page(edition_id, page_number, text_content, image_url, audio_url)
                VALUES (?, ?, ?, ?, ?)
                RETURNING id
                """, UUID.class, editionId, request.pageNumber(), request.textContent().trim(),
                clean(request.imageUrl()), clean(request.audioUrl()));
        updatePageCount(editionId);
        auditService.record(actorEmail, "BOOK_PAGE_CREATED", "BOOK_PAGE", pageId.toString(),
                Map.of("bookId", bookId.toString(), "editionId", editionId.toString()));
        return pageById(editionId, pageId);
    }

    @Transactional
    public BookPageAdminResponse update(
            UUID bookId,
            UUID editionId,
            UUID pageId,
            BookPageWriteRequest request,
            String actorEmail
    ) {
        requireEdition(bookId, editionId);
        validatePageContent(request.textContent(), request.imageUrl());
        Integer currentPageNumber = jdbcTemplate.query("""
                SELECT page_number FROM book_page WHERE id = ? AND edition_id = ?
                """, row -> row.next() ? row.getInt(1) : null, pageId, editionId);
        if (currentPageNumber == null) throw pageNotFound();
        if (request.pageNumber() != currentPageNumber) {
            throw new ApiException("ADMIN_PAGE_ORDER_INVALID", "admin.pages.use_reorder", HttpStatus.BAD_REQUEST);
        }
        int updated = jdbcTemplate.update("""
                UPDATE book_page SET page_number = ?, text_content = ?, image_url = ?, audio_url = ?
                WHERE id = ? AND edition_id = ?
                """, request.pageNumber(), request.textContent().trim(), clean(request.imageUrl()),
                clean(request.audioUrl()), pageId, editionId);
        if (updated == 0) throw pageNotFound();
        updatePageCount(editionId);
        auditService.record(actorEmail, "BOOK_PAGE_UPDATED", "BOOK_PAGE", pageId.toString(),
                Map.of("bookId", bookId.toString(), "editionId", editionId.toString()));
        return pageById(editionId, pageId);
    }

    @Transactional
    public void delete(UUID bookId, UUID editionId, UUID pageId, String actorEmail) {
        requireEdition(bookId, editionId);
        if (jdbcTemplate.update("DELETE FROM book_page WHERE id = ? AND edition_id = ?", pageId, editionId) == 0) {
            throw pageNotFound();
        }
        renumberPages(editionId);
        auditService.record(actorEmail, "BOOK_PAGE_DELETED", "BOOK_PAGE", pageId.toString(),
                Map.of("bookId", bookId.toString(), "editionId", editionId.toString()));
    }

    @Transactional
    public List<BookPageAdminResponse> reorder(
            UUID bookId,
            UUID editionId,
            List<UUID> orderedPageIds,
            String actorEmail
    ) {
        requireEdition(bookId, editionId);
        List<UUID> existingPageIds = jdbcTemplate.query(
                "SELECT id FROM book_page WHERE edition_id = ? ORDER BY page_number",
                (row, index) -> row.getObject(1, UUID.class),
                editionId
        );
        if (orderedPageIds.size() != existingPageIds.size()
                || new HashSet<>(orderedPageIds).size() != orderedPageIds.size()
                || !new HashSet<>(orderedPageIds).equals(new HashSet<>(existingPageIds))) {
            throw new ApiException("ADMIN_PAGE_ORDER_INVALID", "admin.pages.invalid_order", HttpStatus.BAD_REQUEST);
        }
        int offset = existingPageIds.size() + 10001;
        jdbcTemplate.update("UPDATE book_page SET page_number = page_number + ? WHERE edition_id = ?",
                offset, editionId);
        for (int index = 0; index < orderedPageIds.size(); index++) {
            jdbcTemplate.update("UPDATE book_page SET page_number = ? WHERE id = ? AND edition_id = ?",
                    index + 1, orderedPageIds.get(index), editionId);
        }
        jdbcTemplate.update("UPDATE book_edition SET page_count = ? WHERE id = ?", orderedPageIds.size(), editionId);
        auditService.record(actorEmail, "BOOK_PAGES_REORDERED", "BOOK_EDITION", editionId.toString(),
                Map.of("bookId", bookId.toString(), "pageCount", orderedPageIds.size()));
        return list(bookId, editionId);
    }

    @Transactional(readOnly = true)
    public PageImportResultResponse previewImport(UUID bookId, UUID editionId, PageImportRequest request) {
        requireEdition(bookId, editionId);
        ImportValidation validation = validate(request);
        return new PageImportResultResponse(validation.pages().size(), 0, false, validation.errors());
    }

    @Transactional
    public PageImportResultResponse importPages(
            UUID bookId,
            UUID editionId,
            PageImportRequest request,
            String actorEmail
    ) {
        requireEdition(bookId, editionId);
        ImportValidation validation = validate(request);
        if (request.allOrNothing() && !validation.errors().isEmpty()) {
            return new PageImportResultResponse(validation.pages().size(), 0, false, validation.errors());
        }
        if (validation.pages().isEmpty()) {
            return new PageImportResultResponse(0, 0, false, validation.errors());
        }

        jdbcTemplate.update("DELETE FROM book_page WHERE edition_id = ?", editionId);
        List<ParsedPage> pages = validation.pages().stream()
                .sorted(Comparator.comparingInt(ParsedPage::sourcePageNumber))
                .toList();
        for (int index = 0; index < pages.size(); index++) {
            ParsedPage page = pages.get(index);
            jdbcTemplate.update("""
                    INSERT INTO book_page(edition_id, page_number, text_content, image_url, audio_url)
                    VALUES (?, ?, ?, ?, ?)
                    """, editionId, index + 1, page.textContent(), page.imageUrl(), page.audioUrl());
        }
        jdbcTemplate.update("UPDATE book_edition SET page_count = ? WHERE id = ?", pages.size(), editionId);
        auditService.record(actorEmail, "BOOK_PAGES_IMPORTED", "BOOK_EDITION", editionId.toString(),
                Map.of("bookId", bookId.toString(), "format", request.format().name(),
                        "importedCount", pages.size(), "errorCount", validation.errors().size()));
        return new PageImportResultResponse(
                validation.pages().size(),
                pages.size(),
                true,
                validation.errors()
        );
    }

    private ImportValidation validate(PageImportRequest request) {
        List<RawPage> rows;
        List<PageImportErrorResponse> errors = new ArrayList<>();
        try {
            rows = request.format() == PageImportFormat.JSON
                    ? parseJson(request.content(), errors)
                    : parseCsv(request.content(), errors);
        } catch (IllegalArgumentException exception) {
            errors.add(new PageImportErrorResponse(1, "content", "invalid_csv"));
            rows = List.of();
        }
        if (rows.size() > MAX_ROWS) {
            errors.add(new PageImportErrorResponse(1, "content", "too_many_rows"));
            return new ImportValidation(List.of(), errors);
        }

        Set<Integer> seenPageNumbers = new HashSet<>();
        List<ParsedPage> validPages = new ArrayList<>();
        for (RawPage row : rows) {
            boolean valid = true;
            if (row.pageNumber() == null || row.pageNumber() < 1 || row.pageNumber() > MAX_ROWS) {
                errors.add(new PageImportErrorResponse(row.rowNumber(), "pageNumber", "invalid_page_number"));
                valid = false;
            } else if (!seenPageNumbers.add(row.pageNumber())) {
                errors.add(new PageImportErrorResponse(row.rowNumber(), "pageNumber", "duplicate_page_number"));
                valid = false;
            }
            if (row.textContent().length() > 20000) {
                errors.add(new PageImportErrorResponse(row.rowNumber(), "textContent", "text_too_long"));
                valid = false;
            }
            if (length(row.imageUrl()) > 2048) {
                errors.add(new PageImportErrorResponse(row.rowNumber(), "imageUrl", "url_too_long"));
                valid = false;
            }
            if (length(row.audioUrl()) > 2048) {
                errors.add(new PageImportErrorResponse(row.rowNumber(), "audioUrl", "url_too_long"));
                valid = false;
            }
            if (row.textContent().isBlank() && clean(row.imageUrl()) == null) {
                errors.add(new PageImportErrorResponse(row.rowNumber(), "textContent", "page_content_required"));
                valid = false;
            }
            if (valid) {
                validPages.add(new ParsedPage(
                        row.pageNumber(),
                        row.textContent().trim(),
                        clean(row.imageUrl()),
                        clean(row.audioUrl())
                ));
            }
        }
        return new ImportValidation(validPages, errors);
    }

    private List<RawPage> parseJson(String content, List<PageImportErrorResponse> errors) {
        JsonNode root;
        try {
            root = objectMapper.readTree(content);
        } catch (JsonProcessingException exception) {
            errors.add(new PageImportErrorResponse(1, "content", "invalid_json"));
            return List.of();
        }
        if (root == null || !root.isArray()) {
            errors.add(new PageImportErrorResponse(1, "content", "json_array_required"));
            return List.of();
        }
        List<RawPage> rows = new ArrayList<>();
        for (int index = 0; index < root.size(); index++) {
            JsonNode item = root.get(index);
            int rowNumber = index + 1;
            if (!item.isObject()) {
                errors.add(new PageImportErrorResponse(rowNumber, "row", "invalid_row"));
                continue;
            }
            JsonNode pageNumber = field(item, "pageNumber", "page_number");
            rows.add(new RawPage(
                    rowNumber,
                    pageNumber != null && pageNumber.canConvertToInt() ? pageNumber.intValue() : null,
                    text(field(item, "textContent", "text_content")),
                    text(field(item, "imageUrl", "image_url")),
                    text(field(item, "audioUrl", "audio_url"))
            ));
        }
        return rows;
    }

    private List<RawPage> parseCsv(String content, List<PageImportErrorResponse> errors) {
        List<List<String>> records = csvRecords(content);
        if (records.isEmpty()) {
            errors.add(new PageImportErrorResponse(1, "content", "csv_header_required"));
            return List.of();
        }
        List<String> headers = records.getFirst().stream().map(this::normalizeHeader).toList();
        int pageNumberIndex = headers.indexOf("pagenumber");
        int textIndex = headers.indexOf("textcontent");
        int imageIndex = headers.indexOf("imageurl");
        int audioIndex = headers.indexOf("audiourl");
        if (pageNumberIndex < 0 || textIndex < 0) {
            errors.add(new PageImportErrorResponse(1, "header", "csv_header_required"));
            return List.of();
        }
        List<RawPage> rows = new ArrayList<>();
        for (int index = 1; index < records.size(); index++) {
            List<String> record = records.get(index);
            if (record.stream().allMatch(String::isBlank)) continue;
            if (record.size() > headers.size()) {
                errors.add(new PageImportErrorResponse(index + 1, "row", "too_many_columns"));
                continue;
            }
            Integer pageNumber = null;
            try {
                pageNumber = Integer.parseInt(valueAt(record, pageNumberIndex).trim());
            } catch (NumberFormatException ignored) {
                // Validation reports a localized field error for this row.
            }
            rows.add(new RawPage(
                    index + 1,
                    pageNumber,
                    valueAt(record, textIndex),
                    imageIndex < 0 ? "" : valueAt(record, imageIndex),
                    audioIndex < 0 ? "" : valueAt(record, audioIndex)
            ));
        }
        return rows;
    }

    private List<List<String>> csvRecords(String content) {
        List<List<String>> records = new ArrayList<>();
        List<String> record = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int index = 0; index < content.length(); index++) {
            char current = content.charAt(index);
            if (quoted) {
                if (current == '"' && index + 1 < content.length() && content.charAt(index + 1) == '"') {
                    field.append('"');
                    index++;
                } else if (current == '"') {
                    quoted = false;
                } else {
                    field.append(current);
                }
            } else if (current == '"' && field.isEmpty()) {
                quoted = true;
            } else if (current == ',') {
                record.add(field.toString());
                field.setLength(0);
            } else if (current == '\n' || current == '\r') {
                if (current == '\r' && index + 1 < content.length() && content.charAt(index + 1) == '\n') index++;
                record.add(field.toString());
                field.setLength(0);
                records.add(record);
                record = new ArrayList<>();
            } else {
                field.append(current);
            }
        }
        if (quoted) throw new IllegalArgumentException("Unclosed CSV quoted field.");
        if (!record.isEmpty() || !field.isEmpty()) {
            record.add(field.toString());
            records.add(record);
        }
        return records;
    }

    private String normalizeHeader(String header) {
        return header.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
    }

    private String valueAt(List<String> values, int index) {
        return index >= 0 && index < values.size() ? values.get(index) : "";
    }

    private JsonNode field(JsonNode object, String camelCase, String snakeCase) {
        return object.has(camelCase) ? object.get(camelCase) : object.get(snakeCase);
    }

    private String text(JsonNode node) {
        return node == null || node.isNull() ? "" : node.asText("");
    }

    private int length(String value) {
        return value == null ? 0 : value.length();
    }

    private String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private int requireEdition(UUID bookId, UUID editionId) {
        List<Integer> pageCounts = jdbcTemplate.query("""
                SELECT page_count FROM book_edition WHERE id = ? AND book_id = ?
                """, (row, index) -> row.getInt(1), editionId, bookId);
        if (pageCounts.isEmpty()) {
            throw new ApiException("BOOK_EDITION_NOT_FOUND", "book.edition_not_found", HttpStatus.NOT_FOUND);
        }
        return pageCounts.getFirst();
    }

    private void updatePageCount(UUID editionId) {
        jdbcTemplate.update("""
                UPDATE book_edition
                SET page_count = COALESCE((SELECT MAX(page_number) FROM book_page WHERE edition_id = ?), 0)
                WHERE id = ?
                """, editionId, editionId);
    }

    private void renumberPages(UUID editionId) {
        List<UUID> ids = jdbcTemplate.query(
                "SELECT id FROM book_page WHERE edition_id = ? ORDER BY page_number",
                (row, index) -> row.getObject(1, UUID.class),
                editionId
        );
        int offset = 10001;
        jdbcTemplate.update("UPDATE book_page SET page_number = page_number + ? WHERE edition_id = ?",
                offset, editionId);
        for (int index = 0; index < ids.size(); index++) {
            jdbcTemplate.update("UPDATE book_page SET page_number = ? WHERE id = ? AND edition_id = ?",
                    index + 1, ids.get(index), editionId);
        }
        jdbcTemplate.update("UPDATE book_edition SET page_count = ? WHERE id = ?", ids.size(), editionId);
    }

    private void validatePageContent(String textContent, String imageUrl) {
        if (textContent.isBlank() && clean(imageUrl) == null) {
            throw new ApiException(
                    "ADMIN_PAGE_CONTENT_REQUIRED",
                    "admin.pages.content_required",
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    private BookPageAdminResponse pageById(UUID editionId, UUID pageId) {
        List<BookPageAdminResponse> pages = jdbcTemplate.query("""
                SELECT id, page_number, text_content, image_url, audio_url
                FROM book_page WHERE edition_id = ? AND id = ?
                """, this::mapPage, editionId, pageId);
        if (pages.isEmpty()) throw pageNotFound();
        return pages.getFirst();
    }

    private BookPageAdminResponse mapPage(ResultSet row, int index) throws SQLException {
        return new BookPageAdminResponse(
                row.getObject("id", UUID.class),
                row.getInt("page_number"),
                row.getString("text_content"),
                row.getString("image_url"),
                row.getString("audio_url")
        );
    }

    private ApiException pageNotFound() {
        return new ApiException("ADMIN_PAGE_NOT_FOUND", "admin.pages.not_found", HttpStatus.NOT_FOUND);
    }

    private record RawPage(int rowNumber, Integer pageNumber, String textContent, String imageUrl, String audioUrl) {
    }

    private record ParsedPage(int sourcePageNumber, String textContent, String imageUrl, String audioUrl) {
    }

    private record ImportValidation(List<ParsedPage> pages, List<PageImportErrorResponse> errors) {
    }
}
