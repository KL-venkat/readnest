package com.readnest.gamification.service;

import com.readnest.common.exception.ApiException;
import com.readnest.common.security.Role;
import com.readnest.gamification.dto.ClassLeaderboardResponse;
import com.readnest.gamification.dto.LeaderboardEntryResponse;
import com.readnest.gamification.dto.StudentBadgeResponse;
import com.readnest.gamification.dto.StudentBadgesResponse;
import com.readnest.gamification.dto.StudentLeaderboardsResponse;
import com.readnest.gamification.event.GamificationEvent;
import com.readnest.user.entity.UserEntity;
import com.readnest.user.repository.UserRepository;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
public class GamificationService {
    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;
    private final ReadingStreakCalculator streakCalculator;

    public GamificationService(
            JdbcTemplate jdbcTemplate,
            UserRepository userRepository,
            ReadingStreakCalculator streakCalculator
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.userRepository = userRepository;
        this.streakCalculator = streakCalculator;
    }

    @Transactional(readOnly = true)
    public StudentBadgesResponse badges(String email, String requestedLanguage) {
        UserEntity student = requireStudent(email);
        List<ReadingStreakCalculator.DailyActivity> activities = dailyActivities(student.getId());
        var streak = streakCalculator.calculate(
                activities,
                ZoneId.of(student.getTimeZone()),
                Instant.now()
        );
        List<StudentBadgeResponse> badges = jdbcTemplate.query("""
                SELECT badge.code,
                       COALESCE(requested.name, english.name) AS name,
                       COALESCE(requested.description, english.description) AS description,
                       user_badge.awarded_at
                FROM badge
                LEFT JOIN badge_translation requested
                  ON requested.badge_id = badge.id AND requested.language_code = ?
                LEFT JOIN badge_translation english
                  ON english.badge_id = badge.id AND english.language_code = 'en'
                LEFT JOIN user_badge ON user_badge.badge_id = badge.id AND user_badge.user_id = ?
                ORDER BY badge.code
                """, (row, index) -> new StudentBadgeResponse(
                row.getString("code"),
                row.getString("name"),
                row.getString("description"),
                row.getTimestamp("awarded_at") != null,
                timestampToInstant(row.getTimestamp("awarded_at"))
        ), normalizeLanguage(requestedLanguage), student.getId());
        return new StudentBadgesResponse(streak, badges);
    }

    @Transactional(readOnly = true)
    public StudentLeaderboardsResponse studentLeaderboards(String email) {
        UserEntity student = requireStudent(email);
        List<UUID> classIds = jdbcTemplate.query("""
                SELECT classroom.id
                FROM school_class classroom
                JOIN class_membership membership ON membership.class_id = classroom.id
                WHERE membership.student_id = ? AND classroom.leaderboard_enabled = TRUE
                ORDER BY classroom.name
                """, (row, index) -> row.getObject(1, UUID.class), student.getId());
        return new StudentLeaderboardsResponse(classIds.stream()
                .map(this::classLeaderboard)
                .toList());
    }

    @Transactional(readOnly = true)
    public ClassLeaderboardResponse teacherLeaderboard(UUID classId, String email) {
        UserEntity teacher = requireTeacher(email);
        requireOwnedClass(classId, teacher.getId());
        return classLeaderboard(classId);
    }

    @Transactional
    public ClassLeaderboardResponse setLeaderboardEnabled(UUID classId, boolean enabled, String email) {
        UserEntity teacher = requireTeacher(email);
        requireOwnedClass(classId, teacher.getId());
        jdbcTemplate.update(
                "UPDATE school_class SET leaderboard_enabled = ? WHERE id = ?",
                enabled,
                classId
        );
        return classLeaderboard(classId);
    }

    @EventListener
    @Transactional
    public void awardBadges(GamificationEvent event) {
        UUID studentId = event.studentId();
        awardWhen(event, "FIRST_BOOK", """
                SELECT EXISTS (
                    SELECT 1 FROM reading_progress
                    WHERE student_id = ? AND status = 'COMPLETED'
                )
                """, studentId);
        UserEntity student = userRepository.findById(studentId)
                .orElseThrow(() -> new ApiException("USER_NOT_FOUND", "error.not_found", HttpStatus.NOT_FOUND));
        var streak = streakCalculator.calculate(
                dailyActivities(studentId),
                ZoneId.of(student.getTimeZone()),
                Instant.now()
        );
        if (streak.currentDays() >= 7) award(event, "SEVEN_DAY_STREAK", studentId);
        awardWhen(event, "POLYGLOT", """
                SELECT COUNT(*) >= 3
                FROM (
                    SELECT edition.language_code
                    FROM reading_activity activity
                    JOIN reading_session session ON session.id = activity.session_id
                    JOIN book_edition edition ON edition.id = session.edition_id
                    WHERE activity.student_id = ?
                    GROUP BY edition.language_code
                    HAVING SUM(activity.seconds_spent) >= 300
                ) language_activity
                """, studentId);
        awardWhen(event, "QUIZ_MASTER", """
                SELECT COUNT(*) >= 5
                FROM quiz_attempt
                WHERE student_id = ? AND completed_at IS NOT NULL AND score >= 80
                """, studentId);
    }

    private void awardWhen(GamificationEvent event, String code, String eligibilitySql, UUID studentId) {
        Boolean eligible = jdbcTemplate.queryForObject(eligibilitySql, Boolean.class, studentId);
        if (!Boolean.TRUE.equals(eligible)) return;
        award(event, code, studentId);
    }

    private void award(GamificationEvent event, String code, UUID studentId) {
        int inserted = jdbcTemplate.update("""
                INSERT INTO user_badge(user_id, badge_id)
                SELECT ?, badge.id FROM badge WHERE badge.code = ?
                ON CONFLICT (user_id, badge_id) DO NOTHING
                """, studentId, code);
        if (inserted > 0) event.addNewlyEarnedBadge(code);
    }

    private ClassLeaderboardResponse classLeaderboard(UUID classId) {
        List<ClassRow> classes = jdbcTemplate.query("""
                SELECT id, name, leaderboard_enabled
                FROM school_class WHERE id = ?
                """, (row, index) -> new ClassRow(
                row.getObject("id", UUID.class),
                row.getString("name"),
                row.getBoolean("leaderboard_enabled")
        ), classId);
        if (classes.isEmpty()) {
            throw new ApiException("CLASS_NOT_FOUND", "class.not_found", HttpStatus.NOT_FOUND);
        }
        ClassRow classroom = classes.getFirst();
        List<LeaderboardEntryResponse> entries = jdbcTemplate.query("""
                WITH student_points AS (
                    SELECT membership.student_id,
                           split_part(trim(student.display_name), ' ', 1) AS first_name,
                           (
                               COALESCE((
                                   SELECT SUM(session.pages_read)
                                   FROM reading_session session
                                   JOIN book_edition edition ON edition.id = session.edition_id
                                   WHERE session.student_id = membership.student_id
                                     AND EXISTS (
                                         SELECT 1
                                         FROM assignment
                                         JOIN book_edition assigned_edition
                                           ON assigned_edition.id = assignment.edition_id
                                         LEFT JOIN assignment_student target
                                           ON target.assignment_id = assignment.id
                                          AND target.student_id = membership.student_id
                                         WHERE assignment.class_id = membership.class_id
                                           AND assigned_edition.book_id = edition.book_id
                                           AND (
                                               NOT EXISTS (
                                                   SELECT 1 FROM assignment_student selected
                                                   WHERE selected.assignment_id = assignment.id
                                               )
                                               OR target.student_id IS NOT NULL
                                           )
                                     )
                               ), 0)
                               + 25 * COALESCE((
                                   SELECT COUNT(DISTINCT progress.book_id)
                                   FROM reading_progress progress
                                   WHERE progress.student_id = membership.student_id
                                     AND progress.status = 'COMPLETED'
                                     AND EXISTS (
                                         SELECT 1
                                         FROM assignment
                                         JOIN book_edition edition ON edition.id = assignment.edition_id
                                         LEFT JOIN assignment_student target
                                           ON target.assignment_id = assignment.id
                                          AND target.student_id = membership.student_id
                                         WHERE assignment.class_id = membership.class_id
                                           AND edition.book_id = progress.book_id
                                           AND (
                                               NOT EXISTS (
                                                   SELECT 1 FROM assignment_student selected
                                                   WHERE selected.assignment_id = assignment.id
                                               )
                                               OR target.student_id IS NOT NULL
                                           )
                                     )
                               ), 0)
                               + COALESCE((
                                   SELECT FLOOR(SUM(attempt.score))
                                   FROM quiz_attempt attempt
                                   JOIN quiz ON quiz.id = attempt.quiz_id
                                   WHERE attempt.student_id = membership.student_id
                                     AND attempt.completed_at IS NOT NULL
                                     AND EXISTS (
                                         SELECT 1
                                         FROM assignment
                                         JOIN book_edition edition ON edition.id = assignment.edition_id
                                         LEFT JOIN assignment_student target
                                           ON target.assignment_id = assignment.id
                                          AND target.student_id = membership.student_id
                                         WHERE assignment.class_id = membership.class_id
                                           AND edition.book_id = quiz.book_id
                                           AND (attempt.assignment_id IS NULL OR attempt.assignment_id = assignment.id)
                                           AND (
                                               NOT EXISTS (
                                                   SELECT 1 FROM assignment_student selected
                                                   WHERE selected.assignment_id = assignment.id
                                               )
                                               OR target.student_id IS NOT NULL
                                           )
                                     )
                               ), 0)
                           )::INTEGER AS points
                    FROM class_membership membership
                    JOIN app_user student ON student.id = membership.student_id
                    WHERE membership.class_id = ?
                ),
                ranked AS (
                    SELECT student_id, first_name, points,
                           DENSE_RANK() OVER (ORDER BY points DESC) AS rank
                    FROM student_points
                )
                SELECT student_id, first_name, points, rank
                FROM ranked
                ORDER BY rank, first_name, student_id
                """, (row, index) -> new LeaderboardEntryResponse(
                row.getObject("student_id", UUID.class),
                row.getString("first_name"),
                row.getInt("points"),
                row.getInt("rank")
        ), classId);
        return new ClassLeaderboardResponse(classId, classroom.name(), classroom.leaderboardEnabled(), entries);
    }

    private List<ReadingStreakCalculator.DailyActivity> dailyActivities(UUID studentId) {
        return jdbcTemplate.query("""
                SELECT activity_date, SUM(seconds_spent) AS seconds
                FROM reading_activity
                WHERE student_id = ?
                GROUP BY activity_date
                ORDER BY activity_date
                """, (row, index) -> new ReadingStreakCalculator.DailyActivity(
                row.getObject("activity_date", java.time.LocalDate.class),
                row.getInt("seconds")
        ), studentId);
    }

    private UserEntity requireStudent(String email) {
        UserEntity student = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException("USER_NOT_FOUND", "error.not_found", HttpStatus.NOT_FOUND));
        if (student.getRole() != Role.STUDENT) {
            throw new ApiException("FORBIDDEN", "error.forbidden", HttpStatus.FORBIDDEN);
        }
        return student;
    }

    private UserEntity requireTeacher(String email) {
        UserEntity teacher = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException("USER_NOT_FOUND", "error.not_found", HttpStatus.NOT_FOUND));
        if (teacher.getRole() != Role.TEACHER && teacher.getRole() != Role.ADMIN) {
            throw new ApiException("FORBIDDEN", "error.forbidden", HttpStatus.FORBIDDEN);
        }
        return teacher;
    }

    private void requireOwnedClass(UUID classId, UUID teacherId) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM school_class WHERE id = ? AND teacher_id = ?
                """, Integer.class, classId, teacherId);
        if (count == null || count == 0) {
            throw new ApiException("CLASS_NOT_FOUND", "class.not_found", HttpStatus.NOT_FOUND);
        }
    }

    private static Instant timestampToInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private static String normalizeLanguage(String requestedLanguage) {
        if (requestedLanguage == null || requestedLanguage.isBlank()) return "en";
        String primary = requestedLanguage.split(",", 2)[0].trim();
        String normalized = primary.split("-", 2)[0].toLowerCase(java.util.Locale.ROOT);
        return normalized.isBlank() ? "en" : normalized;
    }

    private record ClassRow(UUID id, String name, boolean leaderboardEnabled) {
    }
}
