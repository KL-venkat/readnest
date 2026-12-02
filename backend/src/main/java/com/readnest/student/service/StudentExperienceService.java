package com.readnest.student.service;

import com.readnest.book.dto.BookSummaryResponse;
import com.readnest.book.service.BookCatalogService;
import com.readnest.common.exception.ApiException;
import com.readnest.gamification.event.GamificationEvent;
import com.readnest.gamification.service.ReadingStreakCalculator;
import com.readnest.student.dto.ContinueReadingResponse;
import com.readnest.student.dto.ReadingHeartbeatRequest;
import com.readnest.student.dto.ReadingProgressResponse;
import com.readnest.student.dto.ReadingSessionResponse;
import com.readnest.student.dto.ReadingStreakResponse;
import com.readnest.student.dto.StartReadingSessionRequest;
import com.readnest.student.dto.StudentAssignmentResponse;
import com.readnest.student.dto.StudentHomeResponse;
import com.readnest.user.entity.UserEntity;
import com.readnest.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
public class StudentExperienceService {
    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;
    private final BookCatalogService bookCatalogService;
    private final ReadingStreakCalculator streakCalculator;
    private final ApplicationEventPublisher eventPublisher;

    public StudentExperienceService(
            JdbcTemplate jdbcTemplate,
            UserRepository userRepository,
            BookCatalogService bookCatalogService,
            ReadingStreakCalculator streakCalculator,
            ApplicationEventPublisher eventPublisher
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.userRepository = userRepository;
        this.bookCatalogService = bookCatalogService;
        this.streakCalculator = streakCalculator;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public StudentHomeResponse home(String email) {
        UserEntity student = requireStudent(email);
        UUID studentId = student.getId();
        String readingLevel = jdbcTemplate.queryForObject("""
                SELECT COALESCE((
                    SELECT edition.reading_level
                    FROM reading_progress progress
                    JOIN book_edition edition ON edition.book_id = progress.book_id
                    WHERE progress.student_id = ?
                      AND progress.status IN ('IN_PROGRESS', 'COMPLETED')
                      AND edition.status = 'PUBLISHED'
                    ORDER BY progress.updated_at DESC, edition.language_code
                    LIMIT 1
                ), 'Beginner')
                """, String.class, studentId);

        List<ContinueReadingResponse> continueReading = jdbcTemplate.query("""
                SELECT book_id, last_page
                FROM reading_progress
                WHERE student_id = ? AND status = 'IN_PROGRESS'
                ORDER BY updated_at DESC
                LIMIT 5
                """, (row, index) -> new ContinueReadingResponse(
                bookCatalogService.publicBook(
                        row.getObject("book_id", UUID.class),
                        student.getPreferredLanguageCode(),
                        email
                ),
                row.getInt("last_page")
        ), studentId);

        List<StudentAssignmentResponse> assignments = getAssignments(student);
        LocalDate today = LocalDate.now();
        List<StudentAssignmentResponse> dueSoon = assignments.stream()
                .filter(assignment -> assignment.dueDate() != null)
                .filter(assignment -> !assignment.dueDate().isBefore(today)
                        && !assignment.dueDate().isAfter(today.plusDays(7)))
                .filter(assignment -> !"COMPLETED".equals(assignment.status()))
                .toList();
        ReadingStreakResponse streak = getStreak(student);
        var recommendations = bookCatalogService.library(
                student.getPreferredLanguageCode(), readingLevel, null, null, 0, 6, email
        ).getContent();
        return new StudentHomeResponse(readingLevel, continueReading, dueSoon, streak, recommendations);
    }

    @Transactional(readOnly = true)
    public List<StudentAssignmentResponse> assignments(String email) {
        return getAssignments(requireStudent(email));
    }

    @Transactional(readOnly = true)
    public ReadingProgressResponse progress(UUID bookId, String email) {
        UserEntity student = requireStudent(email);
        BookSummaryResponse edition = bookCatalogService.publicBook(
                bookId, student.getPreferredLanguageCode(), email
        );
        List<ReadingProgressResponse> progress = jdbcTemplate.query("""
                SELECT book_id, last_page, status, updated_at
                FROM reading_progress
                WHERE student_id = ? AND book_id = ?
                """, (row, index) -> new ReadingProgressResponse(
                row.getObject("book_id", UUID.class),
                row.getInt("last_page"),
                edition.pageCount(),
                row.getString("status"),
                row.getTimestamp("updated_at").toInstant()
        ), student.getId(), bookId);
        return progress.isEmpty()
                ? new ReadingProgressResponse(bookId, 0, edition.pageCount(), "NOT_STARTED", null)
                : progress.getFirst();
    }

    @Transactional
    public ReadingSessionResponse startSession(StartReadingSessionRequest request, String email) {
        UserEntity student = requireStudent(email);
        ZoneId timeZone = resolveTimeZone(request.timeZone(), student.getTimeZone());
        if (request.timeZone() != null && !request.timeZone().isBlank()) {
            student.setTimeZone(timeZone.getId());
            jdbcTemplate.update("UPDATE app_user SET time_zone = ? WHERE id = ?", timeZone.getId(), student.getId());
        }
        List<EditionInfo> editions = jdbcTemplate.query("""
                SELECT id, book_id, page_count
                FROM book_edition
                WHERE id = ? AND status = 'PUBLISHED'
                  AND EXISTS (
                      SELECT 1 FROM language
                      WHERE language.code = book_edition.language_code AND language.enabled = TRUE
                  )
                """, (row, index) -> new EditionInfo(
                row.getObject("id", UUID.class),
                row.getObject("book_id", UUID.class),
                row.getInt("page_count")
        ), request.editionId());
        if (editions.isEmpty()) {
            throw new ApiException("BOOK_EDITION_NOT_FOUND", "book.edition_not_found", HttpStatus.NOT_FOUND);
        }
        EditionInfo edition = editions.getFirst();
        List<ProgressInfo> existing = jdbcTemplate.query("""
                SELECT last_page, status
                FROM reading_progress
                WHERE student_id = ? AND book_id = ?
                """, (row, index) -> new ProgressInfo(row.getInt("last_page"), row.getString("status")),
                student.getId(), edition.bookId());
        int lastPage = existing.isEmpty() || "COMPLETED".equals(existing.getFirst().status())
                ? 0
                : Math.min(existing.getFirst().lastPage(), edition.pageCount());
        jdbcTemplate.update("""
                INSERT INTO reading_progress(student_id, book_id, status, last_page)
                VALUES (?, ?, 'IN_PROGRESS', ?)
                ON CONFLICT (student_id, book_id) DO UPDATE
                SET status = 'IN_PROGRESS', last_page = EXCLUDED.last_page,
                    completed_at = NULL, updated_at = CURRENT_TIMESTAMP
                """, student.getId(), edition.bookId(), lastPage);
        UUID sessionId = jdbcTemplate.queryForObject("""
                INSERT INTO reading_session(student_id, edition_id, last_heartbeat_at)
                VALUES (?, ?, CURRENT_TIMESTAMP)
                RETURNING id
                """, UUID.class, student.getId(), request.editionId());
        return new ReadingSessionResponse(
                sessionId, edition.bookId(), request.editionId(), lastPage, edition.pageCount(), "IN_PROGRESS",
                List.of()
        );
    }

    @Transactional
    public ReadingSessionResponse heartbeat(
            UUID sessionId,
            ReadingHeartbeatRequest request,
            String email
    ) {
        UserEntity student = requireStudent(email);
        List<SessionInfo> sessions = jdbcTemplate.query("""
                SELECT session.edition_id, edition.book_id, edition.page_count, session.ended_at,
                       session.started_at, session.last_heartbeat_at
                FROM reading_session session
                JOIN book_edition edition ON edition.id = session.edition_id
                WHERE session.id = ? AND session.student_id = ?
                FOR UPDATE OF session
                """, (row, index) -> new SessionInfo(
                row.getObject("edition_id", UUID.class),
                row.getObject("book_id", UUID.class),
                row.getInt("page_count"),
                row.getTimestamp("ended_at") == null,
                row.getTimestamp("started_at").toInstant(),
                row.getTimestamp("last_heartbeat_at") == null
                        ? null
                        : row.getTimestamp("last_heartbeat_at").toInstant()
        ), sessionId, student.getId());
        if (sessions.isEmpty()) {
            throw new ApiException("READING_SESSION_NOT_FOUND", "error.not_found", HttpStatus.NOT_FOUND);
        }
        SessionInfo session = sessions.getFirst();
        if (!session.active()) {
            throw new ApiException("READING_SESSION_CLOSED", "error.conflict", HttpStatus.CONFLICT);
        }
        if (request.currentPage() > session.pageCount()) {
            throw new ApiException("PAGE_OUT_OF_RANGE", "validation.range", HttpStatus.BAD_REQUEST);
        }
        String status = request.currentPage() == session.pageCount() ? "COMPLETED" : "IN_PROGRESS";
        Instant now = jdbcTemplate.queryForObject("SELECT CURRENT_TIMESTAMP", Timestamp.class).toInstant();
        Instant previousHeartbeat = session.lastHeartbeatAt() == null
                ? session.startedAt()
                : session.lastHeartbeatAt();
        long secondsSinceHeartbeat = Math.min(60, Math.max(0, Duration.between(previousHeartbeat, now).getSeconds()));
        jdbcTemplate.update("""
                INSERT INTO reading_progress(
                    student_id, book_id, status, last_page, seconds_spent, completed_at, updated_at
                )
                VALUES (
                    ?, ?, ?, ?, 0,
                    CASE WHEN ? = 'COMPLETED' THEN CURRENT_TIMESTAMP ELSE NULL END,
                    CURRENT_TIMESTAMP
                )
                ON CONFLICT (student_id, book_id) DO UPDATE
                SET status = EXCLUDED.status,
                    last_page = EXCLUDED.last_page,
                    seconds_spent = reading_progress.seconds_spent + ?,
                    completed_at = EXCLUDED.completed_at,
                    updated_at = CURRENT_TIMESTAMP
                """, student.getId(), session.bookId(), status, request.currentPage(), status, secondsSinceHeartbeat);
        jdbcTemplate.update("""
                UPDATE reading_session
                SET pages_read = GREATEST(pages_read, ?), last_heartbeat_at = ?
                WHERE id = ?
                """, request.currentPage(), Timestamp.from(now), sessionId);
        if (secondsSinceHeartbeat > 0) {
            addReadingActivity(
                    sessionId,
                    student.getId(),
                    session.bookId(),
                    now,
                    Math.toIntExact(secondsSinceHeartbeat),
                    ZoneId.of(student.getTimeZone())
            );
        }
        GamificationEvent event = new GamificationEvent(student.getId());
        eventPublisher.publishEvent(event);
        return new ReadingSessionResponse(
                sessionId, session.bookId(), session.editionId(), request.currentPage(), session.pageCount(), status,
                event.newlyEarnedBadgeCodes()
        );
    }

    @Transactional
    public void endSession(UUID sessionId, String email) {
        UserEntity student = requireStudent(email);
        int updated = jdbcTemplate.update("""
                UPDATE reading_session
                SET ended_at = COALESCE(ended_at, CURRENT_TIMESTAMP)
                WHERE id = ? AND student_id = ?
                """, sessionId, student.getId());
        if (updated == 0) {
            throw new ApiException("READING_SESSION_NOT_FOUND", "error.not_found", HttpStatus.NOT_FOUND);
        }
        eventPublisher.publishEvent(new GamificationEvent(student.getId()));
    }

    private List<StudentAssignmentResponse> getAssignments(UserEntity student) {
        List<AssignmentRow> rows = jdbcTemplate.query("""
                SELECT assignment.id, assignment.due_date, assignment.note, assignment.max_quiz_attempts,
                       school_class.name AS class_name,
                       edition.book_id, edition.language_code,
                       CASE
                           WHEN progress.status = 'COMPLETED' THEN 'COMPLETED'
                           WHEN assignment.due_date < CURRENT_DATE THEN 'OVERDUE'
                           WHEN progress.status = 'IN_PROGRESS' THEN 'IN_PROGRESS'
                           ELSE 'NOT_STARTED'
                       END AS status
                FROM assignment
                JOIN class_membership membership ON membership.class_id = assignment.class_id
                JOIN school_class ON school_class.id = assignment.class_id
                JOIN book_edition edition ON edition.id = assignment.edition_id
                LEFT JOIN reading_progress progress
                  ON progress.student_id = membership.student_id AND progress.book_id = edition.book_id
                WHERE membership.student_id = ?
                  AND (
                      NOT EXISTS (
                          SELECT 1 FROM assignment_student selected
                          WHERE selected.assignment_id = assignment.id
                      )
                      OR EXISTS (
                          SELECT 1 FROM assignment_student selected
                          WHERE selected.assignment_id = assignment.id
                            AND selected.student_id = membership.student_id
                      )
                  )
                ORDER BY assignment.due_date ASC NULLS LAST, assignment.created_at DESC
                """, (row, index) -> new AssignmentRow(
                row.getObject("id", UUID.class),
                row.getObject("due_date", LocalDate.class),
                row.getString("note"),
                row.getInt("max_quiz_attempts"),
                row.getString("class_name"),
                row.getObject("book_id", UUID.class),
                row.getString("language_code"),
                row.getString("status")
        ), student.getId());
        return rows.stream()
                .map(row -> new StudentAssignmentResponse(
                        row.id(),
                        row.className(),
                        row.dueDate(),
                        row.note(),
                        row.status(),
                        bookCatalogService.publicBook(row.bookId(), row.languageCode(), student.getEmail()),
                        row.maxQuizAttempts()
                ))
                .toList();
    }

    private ReadingStreakResponse getStreak(UserEntity student) {
        List<ReadingStreakCalculator.DailyActivity> activities = jdbcTemplate.query("""
                SELECT activity_date, SUM(seconds_spent) AS seconds
                FROM reading_activity
                WHERE student_id = ?
                GROUP BY activity_date
                ORDER BY activity_date
                """, (row, index) -> new ReadingStreakCalculator.DailyActivity(
                row.getObject("activity_date", LocalDate.class),
                row.getInt("seconds")
        ), student.getId());
        return streakCalculator.calculate(activities, ZoneId.of(student.getTimeZone()), Instant.now());
    }

    private ZoneId resolveTimeZone(String requestedTimeZone, String currentTimeZone) {
        String value = requestedTimeZone == null || requestedTimeZone.isBlank()
                ? currentTimeZone
                : requestedTimeZone.trim();
        try {
            return ZoneId.of(value);
        } catch (DateTimeException error) {
            throw new ApiException("INVALID_TIME_ZONE", "validation.time_zone", HttpStatus.BAD_REQUEST);
        }
    }

    private void addReadingActivity(
            UUID sessionId,
            UUID studentId,
            UUID bookId,
            Instant now,
            int seconds,
            ZoneId timeZone
    ) {
        Instant segmentStart = now.minusSeconds(seconds);
        while (segmentStart.isBefore(now)) {
            LocalDate activityDate = streakCalculator.activityDate(segmentStart, timeZone);
            Instant midnight = activityDate.plusDays(1).atStartOfDay(timeZone).toInstant();
            Instant segmentEnd = midnight.isBefore(now) ? midnight : now;
            int segmentSeconds = Math.toIntExact(Duration.between(segmentStart, segmentEnd).getSeconds());
            if (segmentSeconds > 0) {
                jdbcTemplate.update("""
                        INSERT INTO reading_activity(session_id, student_id, book_id, activity_date, seconds_spent)
                        VALUES (?, ?, ?, ?, ?)
                        ON CONFLICT (session_id, activity_date) DO UPDATE
                        SET seconds_spent = reading_activity.seconds_spent + EXCLUDED.seconds_spent
                        """, sessionId, studentId, bookId, activityDate, segmentSeconds);
            }
            segmentStart = segmentEnd;
        }
    }

    private UserEntity requireStudent(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(
                        "UNAUTHENTICATED", "error.unauthenticated", HttpStatus.UNAUTHORIZED
                ));
    }

    private record EditionInfo(UUID id, UUID bookId, int pageCount) {
    }

    private record ProgressInfo(int lastPage, String status) {
    }

    private record SessionInfo(
            UUID editionId,
            UUID bookId,
            int pageCount,
            boolean active,
            Instant startedAt,
            Instant lastHeartbeatAt
    ) {
    }

    private record AssignmentRow(
            UUID id,
            LocalDate dueDate,
            String note,
            int maxQuizAttempts,
            String className,
            UUID bookId,
            String languageCode,
            String status
    ) {
    }
}
