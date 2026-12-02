// Purpose: enforce teacher ownership and provide class, assignment, and report operations.
package com.readnest.teacher.service;

import com.readnest.book.dto.BookSummaryResponse;
import com.readnest.book.service.BookCatalogService;
import com.readnest.common.exception.ApiException;
import com.readnest.common.security.Role;
import com.readnest.teacher.dto.AddStudentRequest;
import com.readnest.teacher.dto.AssignmentCompletionResponse;
import com.readnest.teacher.dto.AssignmentWriteRequest;
import com.readnest.teacher.dto.BookReadingHistoryResponse;
import com.readnest.teacher.dto.ClassStudentResponse;
import com.readnest.teacher.dto.ClassWriteRequest;
import com.readnest.teacher.dto.DailyReadingTimeResponse;
import com.readnest.teacher.dto.JoinClassRequest;
import com.readnest.teacher.dto.QuizScoreResponse;
import com.readnest.teacher.dto.ReadingLevelDistributionResponse;
import com.readnest.teacher.dto.ReadingTimeReportResponse;
import com.readnest.teacher.dto.StudentClassJoinResponse;
import com.readnest.teacher.dto.StudentDailyReadingTimeResponse;
import com.readnest.teacher.dto.TeacherAssignmentResponse;
import com.readnest.teacher.dto.TeacherClassDetailResponse;
import com.readnest.teacher.dto.TeacherClassResponse;
import com.readnest.teacher.dto.TeacherDashboardResponse;
import com.readnest.teacher.dto.TeacherStudentAlertResponse;
import com.readnest.teacher.dto.TeacherStudentProgressResponse;
import com.readnest.user.entity.UserEntity;
import com.readnest.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class TeacherExperienceService {
    private static final String JOIN_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;
    private final BookCatalogService bookCatalogService;

    public TeacherExperienceService(
            JdbcTemplate jdbcTemplate,
            UserRepository userRepository,
            BookCatalogService bookCatalogService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.userRepository = userRepository;
        this.bookCatalogService = bookCatalogService;
    }

    @Transactional(readOnly = true)
    public TeacherDashboardResponse dashboard(String email) {
        UUID teacherId = requireTeacher(email).getId();
        List<TeacherClassResponse> classes = listClasses(teacherId);
        int activeClassCount = (int) classes.stream().filter(classroom -> classroom.archivedAt() == null).count();
        int studentCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(DISTINCT membership.student_id)
                FROM class_membership membership
                JOIN school_class classroom ON classroom.id = membership.class_id
                WHERE classroom.teacher_id = ? AND classroom.archived_at IS NULL
                """, Integer.class, teacherId);
        int activeReaders = jdbcTemplate.queryForObject("""
                SELECT COUNT(DISTINCT activity.student_id)
                FROM reading_activity activity
                WHERE activity.activity_date >= CURRENT_DATE - 6
                  AND activity.student_id IN (
                      SELECT DISTINCT membership.student_id
                      FROM class_membership membership
                      JOIN school_class classroom ON classroom.id = membership.class_id
                      WHERE classroom.teacher_id = ? AND classroom.archived_at IS NULL
                  )
                """, Integer.class, teacherId);
        int overdueAssignments = jdbcTemplate.queryForObject("""
                SELECT COUNT(DISTINCT assignment.id)
                FROM assignment
                JOIN school_class classroom ON classroom.id = assignment.class_id
                WHERE classroom.teacher_id = ?
                  AND classroom.archived_at IS NULL
                  AND assignment.due_date < CURRENT_DATE
                  AND EXISTS (
                      SELECT 1
                      FROM class_membership membership
                      LEFT JOIN assignment_student target
                        ON target.assignment_id = assignment.id
                       AND target.student_id = membership.student_id
                      JOIN book_edition edition ON edition.id = assignment.edition_id
                      LEFT JOIN reading_progress progress
                        ON progress.student_id = membership.student_id
                       AND progress.book_id = edition.book_id
                      WHERE membership.class_id = assignment.class_id
                        AND (
                            NOT EXISTS (
                                SELECT 1 FROM assignment_student selected
                                WHERE selected.assignment_id = assignment.id
                            )
                            OR target.student_id IS NOT NULL
                        )
                        AND COALESCE(progress.status, '') <> 'COMPLETED'
                  )
                """, Integer.class, teacherId);

        return new TeacherDashboardResponse(
                activeClassCount,
                studentCount,
                activeReaders,
                overdueAssignments,
                completionForTeacher(teacherId),
                readingTimeTotals(teacherId, null, 7),
                readingLevelsForTeacher(teacherId),
                classes
        );
    }

    @Transactional(readOnly = true)
    public List<TeacherClassResponse> classes(String email) {
        return listClasses(requireTeacher(email).getId());
    }

    @Transactional
    public TeacherClassResponse createClass(ClassWriteRequest request, String email) {
        UUID teacherId = requireTeacher(email).getId();
        UUID classId = jdbcTemplate.queryForObject("""
                INSERT INTO school_class(teacher_id, name, join_code)
                VALUES (?, ?, ?)
                RETURNING id
                """, UUID.class, teacherId, request.name().trim(), newJoinCode());
        return classResponse(classId);
    }

    @Transactional(readOnly = true)
    public TeacherClassDetailResponse classDetail(UUID classId, String email) {
        UUID teacherId = requireTeacher(email).getId();
        requireOwnedClass(classId, teacherId);
        return new TeacherClassDetailResponse(
                classResponse(classId),
                classStudents(classId),
                assignmentsForClass(classId, email)
        );
    }

    @Transactional
    public TeacherClassResponse updateClass(UUID classId, ClassWriteRequest request, String email) {
        UUID teacherId = requireTeacher(email).getId();
        requireActiveOwnedClass(classId, teacherId);
        jdbcTemplate.update("UPDATE school_class SET name = ? WHERE id = ?", request.name().trim(), classId);
        return classResponse(classId);
    }

    @Transactional
    public TeacherClassResponse archiveClass(UUID classId, String email) {
        UUID teacherId = requireTeacher(email).getId();
        requireOwnedClass(classId, teacherId);
        jdbcTemplate.update("""
                UPDATE school_class
                SET archived_at = COALESCE(archived_at, CURRENT_TIMESTAMP)
                WHERE id = ?
                """, classId);
        return classResponse(classId);
    }

    @Transactional
    public TeacherClassResponse regenerateJoinCode(UUID classId, String email) {
        UUID teacherId = requireTeacher(email).getId();
        requireActiveOwnedClass(classId, teacherId);
        jdbcTemplate.update(
                "UPDATE school_class SET join_code = ? WHERE id = ?",
                newJoinCode(),
                classId
        );
        return classResponse(classId);
    }

    @Transactional
    public ClassStudentResponse addStudent(UUID classId, AddStudentRequest request, String email) {
        UUID teacherId = requireTeacher(email).getId();
        requireActiveOwnedClass(classId, teacherId);
        UserEntity student = userRepository.findByEmailIgnoreCase(request.email().trim())
                .filter(user -> user.getRole() == Role.STUDENT)
                .orElseThrow(() -> new ApiException(
                        "STUDENT_NOT_FOUND", "class.student_not_found", HttpStatus.NOT_FOUND
                ));
        int inserted = jdbcTemplate.update("""
                INSERT INTO class_membership(class_id, student_id)
                VALUES (?, ?)
                ON CONFLICT (class_id, student_id) DO NOTHING
                """, classId, student.getId());
        if (inserted == 0) {
            throw new ApiException("STUDENT_ALREADY_IN_CLASS", "class.student_already_joined", HttpStatus.CONFLICT);
        }
        return classStudents(classId).stream()
                .filter(member -> member.studentId().equals(student.getId()))
                .findFirst()
                .orElseThrow(() -> new ApiException("STUDENT_NOT_FOUND", "class.student_not_found", HttpStatus.NOT_FOUND));
    }

    @Transactional
    public void removeStudent(UUID classId, UUID studentId, String email) {
        UUID teacherId = requireTeacher(email).getId();
        requireActiveOwnedClass(classId, teacherId);
        if (jdbcTemplate.update(
                "DELETE FROM class_membership WHERE class_id = ? AND student_id = ?",
                classId,
                studentId
        ) == 0) {
            throw new ApiException("CLASS_STUDENT_NOT_FOUND", "class.student_not_found", HttpStatus.NOT_FOUND);
        }
    }

    @Transactional
    public TeacherAssignmentResponse createAssignment(
            UUID classId,
            AssignmentWriteRequest request,
            String email
    ) {
        UUID teacherId = requireTeacher(email).getId();
        requireActiveOwnedClass(classId, teacherId);
        validateAssignmentRequest(classId, request);
        UUID assignmentId = jdbcTemplate.queryForObject("""
                INSERT INTO assignment(
                    class_id, teacher_id, edition_id, due_date, note, max_quiz_attempts
                )
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING id
                """, UUID.class, classId, teacherId, request.editionId(), request.dueDate(),
                cleanNote(request.note()), request.maxQuizAttempts() == null ? 3 : request.maxQuizAttempts());
        insertAssignmentTargets(assignmentId, request.studentIds());
        return assignmentResponse(assignmentId, email);
    }

    @Transactional
    public TeacherAssignmentResponse updateAssignment(
            UUID classId,
            UUID assignmentId,
            AssignmentWriteRequest request,
            String email
    ) {
        UUID teacherId = requireTeacher(email).getId();
        requireActiveOwnedClass(classId, teacherId);
        validateAssignmentRequest(classId, request);
        if (jdbcTemplate.update("""
                UPDATE assignment
                SET edition_id = ?, due_date = ?, note = ?, max_quiz_attempts = ?
                WHERE id = ? AND class_id = ? AND teacher_id = ?
                """, request.editionId(), request.dueDate(), cleanNote(request.note()),
                request.maxQuizAttempts() == null ? 3 : request.maxQuizAttempts(),
                assignmentId, classId, teacherId) == 0) {
            throw new ApiException("ASSIGNMENT_NOT_FOUND", "class.assignment_not_found", HttpStatus.NOT_FOUND);
        }
        jdbcTemplate.update("DELETE FROM assignment_student WHERE assignment_id = ?", assignmentId);
        insertAssignmentTargets(assignmentId, request.studentIds());
        return assignmentResponse(assignmentId, email);
    }

    @Transactional
    public void deleteAssignment(UUID classId, UUID assignmentId, String email) {
        UUID teacherId = requireTeacher(email).getId();
        requireActiveOwnedClass(classId, teacherId);
        if (jdbcTemplate.update("""
                DELETE FROM assignment
                WHERE id = ? AND class_id = ? AND teacher_id = ?
                """, assignmentId, classId, teacherId) == 0) {
            throw new ApiException("ASSIGNMENT_NOT_FOUND", "class.assignment_not_found", HttpStatus.NOT_FOUND);
        }
    }

    @Transactional
    public StudentClassJoinResponse joinClass(JoinClassRequest request, String email) {
        UserEntity student = requireStudent(email);
        List<JoinClassRow> classrooms = jdbcTemplate.query("""
                SELECT classroom.id, classroom.name, teacher.display_name
                FROM school_class classroom
                JOIN app_user teacher ON teacher.id = classroom.teacher_id
                WHERE classroom.join_code = ? AND classroom.archived_at IS NULL
                """, (row, index) -> new JoinClassRow(
                row.getObject("id", UUID.class),
                row.getString("name"),
                row.getString("display_name")
        ), request.joinCode().trim().toUpperCase());
        if (classrooms.isEmpty()) {
            throw new ApiException("CLASS_CODE_INVALID", "class.invalid_join_code", HttpStatus.NOT_FOUND);
        }
        JoinClassRow classroom = classrooms.getFirst();
        int inserted = jdbcTemplate.update("""
                INSERT INTO class_membership(class_id, student_id)
                VALUES (?, ?)
                ON CONFLICT (class_id, student_id) DO NOTHING
                """, classroom.classId(), student.getId());
        if (inserted == 0) {
            throw new ApiException("STUDENT_ALREADY_IN_CLASS", "class.student_already_joined", HttpStatus.CONFLICT);
        }
        Instant joinedAt = jdbcTemplate.queryForObject("""
                SELECT joined_at FROM class_membership WHERE class_id = ? AND student_id = ?
                """, (row, index) -> row.getTimestamp(1).toInstant(), classroom.classId(), student.getId());
        return new StudentClassJoinResponse(
                classroom.classId(), classroom.name(), classroom.teacherName(), joinedAt
        );
    }

    @Transactional(readOnly = true)
    public List<AssignmentCompletionResponse> assignmentCompletion(UUID classId, String email) {
        UUID teacherId = requireTeacher(email).getId();
        requireOwnedClass(classId, teacherId);
        return completionForClass(classId);
    }

    @Transactional(readOnly = true)
    public ReadingTimeReportResponse readingTime(UUID classId, int days, String email) {
        UUID teacherId = requireTeacher(email).getId();
        requireOwnedClass(classId, teacherId);
        validateReportDays(days);
        LocalDate startDate = databaseToday().minusDays(days - 1L);
        String scope = " AND activity.student_id IN (SELECT student_id FROM class_membership WHERE class_id = ?)";
        List<DailyReadingTimeResponse> daily = readingTimeTotals(teacherId, classId, days);
        List<StudentDailyReadingTimeResponse> perStudent = jdbcTemplate.query("""
                SELECT activity.student_id, student.display_name, activity.activity_date,
                       SUM(activity.seconds_spent) AS seconds
                FROM reading_activity activity
                JOIN app_user student ON student.id = activity.student_id
                WHERE activity.activity_date >= ?
                """ + scope + """
                GROUP BY activity.student_id, student.display_name, activity.activity_date
                ORDER BY activity.activity_date, student.display_name
                """, (row, index) -> new StudentDailyReadingTimeResponse(
                row.getObject("student_id", UUID.class),
                row.getString("display_name"),
                row.getObject("activity_date", LocalDate.class),
                row.getLong("seconds")
        ), startDate, classId);
        return new ReadingTimeReportResponse(days, daily, perStudent);
    }

    @Transactional(readOnly = true)
    public List<ReadingLevelDistributionResponse> readingLevels(UUID classId, String email) {
        UUID teacherId = requireTeacher(email).getId();
        requireOwnedClass(classId, teacherId);
        return readingLevelsForClass(classId);
    }

    @Transactional(readOnly = true)
    public List<TeacherStudentAlertResponse> alerts(UUID classId, String email) {
        UUID teacherId = requireTeacher(email).getId();
        requireOwnedClass(classId, teacherId);
        return jdbcTemplate.query("""
                SELECT student.id AS student_id, student.display_name, student.email,
                       activity.last_activity_date,
                       CASE WHEN activity.last_activity_date IS NULL THEN NULL
                            ELSE CURRENT_DATE - activity.last_activity_date END AS inactive_days,
                       overdue.assignment_count AS overdue_assignment_count
                FROM class_membership membership
                JOIN app_user student ON student.id = membership.student_id
                LEFT JOIN LATERAL (
                    SELECT MAX(activity_date) AS last_activity_date
                    FROM reading_activity
                    WHERE student_id = membership.student_id
                ) activity ON TRUE
                LEFT JOIN LATERAL (
                    SELECT COUNT(DISTINCT assignment.id) AS assignment_count
                    FROM assignment
                    LEFT JOIN assignment_student target
                      ON target.assignment_id = assignment.id
                     AND target.student_id = membership.student_id
                    JOIN book_edition edition ON edition.id = assignment.edition_id
                    LEFT JOIN reading_progress progress
                      ON progress.student_id = membership.student_id
                     AND progress.book_id = edition.book_id
                    WHERE assignment.class_id = membership.class_id
                      AND assignment.due_date < CURRENT_DATE
                      AND (
                          NOT EXISTS (
                              SELECT 1 FROM assignment_student selected
                              WHERE selected.assignment_id = assignment.id
                          )
                          OR target.student_id IS NOT NULL
                      )
                      AND COALESCE(progress.status, '') <> 'COMPLETED'
                ) overdue ON TRUE
                WHERE membership.class_id = ?
                  AND (
                      overdue.assignment_count > 0
                      OR activity.last_activity_date IS NULL
                      OR activity.last_activity_date <= CURRENT_DATE - 7
                  )
                ORDER BY overdue.assignment_count DESC, activity.last_activity_date NULLS FIRST,
                         student.display_name
                """, (row, index) -> new TeacherStudentAlertResponse(
                row.getObject("student_id", UUID.class),
                row.getString("display_name"),
                row.getString("email"),
                row.getObject("last_activity_date", LocalDate.class),
                (Integer) row.getObject("inactive_days"),
                row.getInt("overdue_assignment_count")
        ), classId);
    }

    @Transactional(readOnly = true)
    public TeacherStudentProgressResponse studentProgress(UUID classId, UUID studentId, String email) {
        UUID teacherId = requireTeacher(email).getId();
        requireOwnedClass(classId, teacherId);
        List<StudentRow> students = jdbcTemplate.query("""
                SELECT student.id, student.display_name, student.email,
                       (SELECT MAX(activity.activity_date)
                        FROM reading_activity activity
                        WHERE activity.student_id = student.id) AS last_activity_date
                FROM class_membership membership
                JOIN app_user student ON student.id = membership.student_id
                WHERE membership.class_id = ? AND student.id = ?
                """, (row, index) -> new StudentRow(
                row.getObject("id", UUID.class),
                row.getString("display_name"),
                row.getString("email"),
                row.getObject("last_activity_date", LocalDate.class)
        ), classId, studentId);
        if (students.isEmpty()) {
            throw new ApiException("CLASS_STUDENT_NOT_FOUND", "class.student_not_found", HttpStatus.NOT_FOUND);
        }
        StudentRow student = students.getFirst();
        List<BookReadingHistoryResponse> history = jdbcTemplate.query("""
                SELECT progress.book_id, edition.title, edition.reading_level, progress.status,
                       progress.last_page, edition.page_count, progress.seconds_spent, progress.updated_at
                FROM reading_progress progress
                JOIN LATERAL (
                    SELECT book_edition.title, book_edition.reading_level, book_edition.page_count
                    FROM book_edition
                    WHERE book_edition.book_id = progress.book_id
                      AND book_edition.status = 'PUBLISHED'
                    ORDER BY CASE WHEN book_edition.language_code = 'en' THEN 0 ELSE 1 END,
                             book_edition.language_code
                    LIMIT 1
                ) edition ON TRUE
                WHERE progress.student_id = ?
                ORDER BY progress.updated_at DESC, edition.title
                """, (row, index) -> new BookReadingHistoryResponse(
                row.getObject("book_id", UUID.class),
                row.getString("title"),
                row.getString("reading_level"),
                row.getString("status"),
                row.getInt("last_page"),
                row.getInt("page_count"),
                row.getLong("seconds_spent"),
                row.getTimestamp("updated_at").toInstant()
        ), studentId);
        List<QuizScoreResponse> quizScores = jdbcTemplate.query("""
                SELECT attempt.id, edition.title AS book_title, attempt.score, attempt.completed_at
                FROM quiz_attempt attempt
                JOIN quiz ON quiz.id = attempt.quiz_id
                JOIN LATERAL (
                    SELECT book_edition.title
                    FROM book_edition
                    WHERE book_edition.book_id = quiz.book_id
                      AND book_edition.status = 'PUBLISHED'
                    ORDER BY CASE WHEN book_edition.language_code = 'en' THEN 0 ELSE 1 END,
                             book_edition.language_code
                    LIMIT 1
                ) edition ON TRUE
                WHERE attempt.student_id = ?
                  AND attempt.completed_at IS NOT NULL
                  AND EXISTS (
                      SELECT 1
                      FROM assignment
                      JOIN book_edition assigned_edition ON assigned_edition.id = assignment.edition_id
                      LEFT JOIN assignment_student target
                        ON target.assignment_id = assignment.id
                       AND target.student_id = attempt.student_id
                      WHERE assignment.class_id = ?
                        AND assigned_edition.book_id = quiz.book_id
                        AND (
                            NOT EXISTS (
                                SELECT 1 FROM assignment_student selected
                                WHERE selected.assignment_id = assignment.id
                            )
                            OR target.student_id IS NOT NULL
                        )
                  )
                ORDER BY attempt.completed_at DESC NULLS LAST, attempt.started_at DESC
                LIMIT 25
                """, (row, index) -> new QuizScoreResponse(
                row.getObject("id", UUID.class),
                row.getString("book_title"),
                row.getBigDecimal("score"),
                timestampToInstant(row.getTimestamp("completed_at"))
        ), studentId, classId);
        return new TeacherStudentProgressResponse(
                student.studentId(), student.displayName(), student.email(),
                student.lastActivityDate(), history, quizScores
        );
    }

    @Transactional(readOnly = true)
    public String progressCsv(UUID classId, String email) {
        UUID teacherId = requireTeacher(email).getId();
        requireOwnedClass(classId, teacherId);
        List<String[]> rows = jdbcTemplate.query("""
                SELECT classroom.name AS class_name, student.display_name, student.email,
                       edition.title AS book_title, assignment.due_date,
                       CASE
                           WHEN progress.status = 'COMPLETED' THEN 'COMPLETED'
                           WHEN assignment.due_date < CURRENT_DATE THEN 'OVERDUE'
                           WHEN progress.status = 'IN_PROGRESS' THEN 'IN_PROGRESS'
                           ELSE 'NOT_STARTED'
                       END AS status,
                       COALESCE(progress.last_page, 0) AS last_page,
                       edition.page_count,
                       COALESCE(progress.seconds_spent, 0) AS seconds_spent,
                       (SELECT MAX(activity.activity_date)
                        FROM reading_activity activity
                        WHERE activity.student_id = student.id) AS last_activity_date
                FROM assignment
                JOIN school_class classroom ON classroom.id = assignment.class_id
                JOIN book_edition edition ON edition.id = assignment.edition_id
                JOIN class_membership membership ON membership.class_id = classroom.id
                JOIN app_user student ON student.id = membership.student_id
                LEFT JOIN assignment_student target
                  ON target.assignment_id = assignment.id
                 AND target.student_id = student.id
                LEFT JOIN reading_progress progress
                  ON progress.student_id = student.id
                 AND progress.book_id = edition.book_id
                WHERE classroom.id = ?
                  AND (
                      NOT EXISTS (
                          SELECT 1 FROM assignment_student selected
                          WHERE selected.assignment_id = assignment.id
                      )
                      OR target.student_id IS NOT NULL
                  )
                ORDER BY student.display_name, edition.title, assignment.due_date NULLS LAST
                """, (row, index) -> new String[]{
                row.getString("class_name"),
                row.getString("display_name"),
                row.getString("email"),
                row.getString("book_title"),
                row.getObject("due_date", LocalDate.class) == null
                        ? ""
                        : row.getObject("due_date", LocalDate.class).toString(),
                row.getString("status"),
                Integer.toString(row.getInt("last_page")),
                Integer.toString(row.getInt("page_count")),
                Long.toString(row.getLong("seconds_spent")),
                row.getObject("last_activity_date", LocalDate.class) == null
                        ? ""
                        : row.getObject("last_activity_date", LocalDate.class).toString()
        }, classId);
        StringBuilder csv = new StringBuilder("\uFEFF");
        appendCsvRow(csv, "class_name", "student_name", "student_email", "book_title", "due_date",
                "status", "last_page", "page_count", "seconds_spent", "last_activity_date");
        rows.forEach(row -> appendCsvRow(csv, row));
        return csv.toString();
    }

    private List<TeacherClassResponse> listClasses(UUID teacherId) {
        return jdbcTemplate.query("""
                SELECT classroom.id, classroom.name, classroom.join_code, classroom.created_at,
                       classroom.archived_at, classroom.leaderboard_enabled,
                       COUNT(DISTINCT membership.student_id) AS student_count,
                       COUNT(DISTINCT assignment.id) AS assignment_count
                FROM school_class classroom
                LEFT JOIN class_membership membership ON membership.class_id = classroom.id
                LEFT JOIN assignment ON assignment.class_id = classroom.id
                WHERE classroom.teacher_id = ?
                GROUP BY classroom.id
                ORDER BY classroom.archived_at NULLS FIRST, classroom.created_at DESC
                """, (row, index) -> new TeacherClassResponse(
                row.getObject("id", UUID.class),
                row.getString("name"),
                row.getString("join_code"),
                row.getTimestamp("created_at").toInstant(),
                timestampToInstant(row.getTimestamp("archived_at")),
                row.getInt("student_count"),
                row.getInt("assignment_count"),
                row.getBoolean("leaderboard_enabled")
        ), teacherId);
    }

    private TeacherClassResponse classResponse(UUID classId) {
        return jdbcTemplate.query("""
                SELECT classroom.id, classroom.name, classroom.join_code, classroom.created_at,
                       classroom.archived_at, classroom.leaderboard_enabled,
                       (SELECT COUNT(*) FROM class_membership WHERE class_id = classroom.id) AS student_count,
                       (SELECT COUNT(*) FROM assignment WHERE class_id = classroom.id) AS assignment_count
                FROM school_class classroom
                WHERE classroom.id = ?
                """, (row, index) -> new TeacherClassResponse(
                row.getObject("id", UUID.class),
                row.getString("name"),
                row.getString("join_code"),
                row.getTimestamp("created_at").toInstant(),
                timestampToInstant(row.getTimestamp("archived_at")),
                row.getInt("student_count"),
                row.getInt("assignment_count"),
                row.getBoolean("leaderboard_enabled")
        ), classId).stream().findFirst().orElseThrow(
                () -> new ApiException("CLASS_NOT_FOUND", "class.not_found", HttpStatus.NOT_FOUND)
        );
    }

    private List<ClassStudentResponse> classStudents(UUID classId) {
        return jdbcTemplate.query("""
                SELECT student.id AS student_id, student.display_name, student.email, membership.joined_at,
                       activity.last_activity_date, COALESCE(level.reading_level, 'Unassessed') AS reading_level,
                       COALESCE(time_spent.seconds_spent, 0) AS seconds_spent,
                       COALESCE(assignment_counts.completed_assignments, 0) AS completed_assignments,
                       COALESCE(assignment_counts.total_assignments, 0) AS total_assignments,
                       CASE
                           WHEN COALESCE(assignment_counts.total_assignments, 0) = 0 THEN 'NOT_STARTED'
                           WHEN assignment_counts.completed_assignments = assignment_counts.total_assignments
                               THEN 'COMPLETED'
                           WHEN assignment_counts.in_progress_assignments > 0 THEN 'IN_PROGRESS'
                           ELSE 'NOT_STARTED'
                       END AS status
                FROM class_membership membership
                JOIN app_user student ON student.id = membership.student_id
                LEFT JOIN LATERAL (
                    SELECT MAX(activity_date) AS last_activity_date
                    FROM reading_activity
                    WHERE student_id = student.id
                ) activity ON TRUE
                LEFT JOIN LATERAL (
                    SELECT SUM(seconds_spent) AS seconds_spent
                    FROM reading_progress
                    WHERE student_id = student.id
                ) time_spent ON TRUE
                LEFT JOIN LATERAL (
                    SELECT edition.reading_level
                    FROM reading_progress progress
                    JOIN book_edition edition ON edition.book_id = progress.book_id
                    WHERE progress.student_id = student.id
                      AND edition.status = 'PUBLISHED'
                    ORDER BY progress.updated_at DESC, edition.language_code
                    LIMIT 1
                ) level ON TRUE
                LEFT JOIN LATERAL (
                    SELECT COUNT(DISTINCT assignment.id) AS total_assignments,
                           COUNT(DISTINCT assignment.id) FILTER (
                               WHERE progress.status = 'COMPLETED'
                           ) AS completed_assignments,
                           COUNT(DISTINCT assignment.id) FILTER (
                               WHERE progress.status = 'IN_PROGRESS'
                           ) AS in_progress_assignments
                    FROM assignment
                    JOIN book_edition edition ON edition.id = assignment.edition_id
                    LEFT JOIN assignment_student target
                      ON target.assignment_id = assignment.id
                     AND target.student_id = student.id
                    LEFT JOIN reading_progress progress
                      ON progress.student_id = student.id
                     AND progress.book_id = edition.book_id
                    WHERE assignment.class_id = membership.class_id
                      AND (
                          NOT EXISTS (
                              SELECT 1 FROM assignment_student selected
                              WHERE selected.assignment_id = assignment.id
                          )
                          OR target.student_id IS NOT NULL
                      )
                ) assignment_counts ON TRUE
                WHERE membership.class_id = ?
                ORDER BY student.display_name, student.id
                """, (row, index) -> new ClassStudentResponse(
                row.getObject("student_id", UUID.class),
                row.getString("display_name"),
                row.getString("email"),
                row.getTimestamp("joined_at").toInstant(),
                row.getObject("last_activity_date", LocalDate.class),
                row.getString("reading_level"),
                row.getLong("seconds_spent"),
                row.getInt("completed_assignments"),
                row.getInt("total_assignments"),
                row.getString("status")
        ), classId);
    }

    private List<TeacherAssignmentResponse> assignmentsForClass(UUID classId, String email) {
        List<AssignmentRaw> assignments = jdbcTemplate.query("""
                SELECT assignment.id, assignment.class_id, assignment.edition_id, edition.book_id,
                       edition.language_code, assignment.due_date, assignment.note,
                       assignment.max_quiz_attempts,
                       COUNT(membership.student_id) AS total_students,
                       COUNT(membership.student_id) FILTER (
                           WHERE progress.status = 'COMPLETED'
                       ) AS completed_students
                FROM assignment
                JOIN book_edition edition ON edition.id = assignment.edition_id
                LEFT JOIN class_membership membership
                  ON membership.class_id = assignment.class_id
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
                LEFT JOIN reading_progress progress
                  ON progress.student_id = membership.student_id
                 AND progress.book_id = edition.book_id
                WHERE assignment.class_id = ?
                GROUP BY assignment.id, edition.book_id, edition.language_code
                ORDER BY assignment.due_date NULLS LAST, assignment.created_at DESC
                """, (row, index) -> new AssignmentRaw(
                row.getObject("id", UUID.class),
                row.getObject("class_id", UUID.class),
                row.getObject("edition_id", UUID.class),
                row.getObject("book_id", UUID.class),
                row.getString("language_code"),
                row.getObject("due_date", LocalDate.class),
                row.getString("note"),
                row.getInt("completed_students"),
                row.getInt("total_students"),
                row.getInt("max_quiz_attempts")
        ), classId);
        return assignments.stream().map(assignment -> assignmentResponse(assignment, email)).toList();
    }

    private TeacherAssignmentResponse assignmentResponse(UUID assignmentId, String email) {
        AssignmentRaw raw = jdbcTemplate.query("""
                SELECT assignment.id, assignment.class_id, assignment.edition_id, edition.book_id,
                       edition.language_code, assignment.due_date, assignment.note,
                       assignment.max_quiz_attempts,
                       COUNT(membership.student_id) AS total_students,
                       COUNT(membership.student_id) FILTER (
                           WHERE progress.status = 'COMPLETED'
                       ) AS completed_students
                FROM assignment
                JOIN book_edition edition ON edition.id = assignment.edition_id
                LEFT JOIN class_membership membership
                  ON membership.class_id = assignment.class_id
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
                LEFT JOIN reading_progress progress
                  ON progress.student_id = membership.student_id
                 AND progress.book_id = edition.book_id
                WHERE assignment.id = ?
                GROUP BY assignment.id, edition.book_id, edition.language_code
                """, (row, index) -> new AssignmentRaw(
                row.getObject("id", UUID.class),
                row.getObject("class_id", UUID.class),
                row.getObject("edition_id", UUID.class),
                row.getObject("book_id", UUID.class),
                row.getString("language_code"),
                row.getObject("due_date", LocalDate.class),
                row.getString("note"),
                row.getInt("completed_students"),
                row.getInt("total_students"),
                row.getInt("max_quiz_attempts")
        ), assignmentId).stream().findFirst().orElseThrow(
                () -> new ApiException("ASSIGNMENT_NOT_FOUND", "class.assignment_not_found", HttpStatus.NOT_FOUND)
        );
        return assignmentResponse(raw, email);
    }

    private TeacherAssignmentResponse assignmentResponse(AssignmentRaw raw, String email) {
        List<UUID> targetIds = jdbcTemplate.query("""
                SELECT student_id FROM assignment_student
                WHERE assignment_id = ?
                ORDER BY student_id
                """, (row, index) -> row.getObject(1, UUID.class), raw.assignmentId());
        BookSummaryResponse book = bookCatalogService.publicBook(
                raw.bookId(), raw.languageCode(), email
        );
        double completionRate = raw.totalStudents() == 0
                ? 0
                : Math.round(raw.completedStudents() * 1000.0 / raw.totalStudents()) / 10.0;
        return new TeacherAssignmentResponse(
                raw.assignmentId(),
                raw.classId(),
                book,
                raw.dueDate(),
                raw.note(),
                raw.completedStudents(),
                raw.totalStudents(),
                completionRate,
                targetIds,
                raw.maxQuizAttempts()
        );
    }

    private List<AssignmentCompletionResponse> completionForClass(UUID classId) {
        return jdbcTemplate.query("""
                SELECT assignment.id AS assignment_id, classroom.id AS class_id, classroom.name AS class_name,
                       edition.title AS book_title, assignment.due_date,
                       COUNT(membership.student_id) AS total_students,
                       COUNT(membership.student_id) FILTER (
                           WHERE progress.status = 'COMPLETED'
                       ) AS completed_students
                FROM assignment
                JOIN school_class classroom ON classroom.id = assignment.class_id
                JOIN book_edition edition ON edition.id = assignment.edition_id
                LEFT JOIN class_membership membership
                  ON membership.class_id = assignment.class_id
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
                LEFT JOIN reading_progress progress
                  ON progress.student_id = membership.student_id
                 AND progress.book_id = edition.book_id
                WHERE assignment.class_id = ?
                GROUP BY assignment.id, classroom.id, edition.title
                ORDER BY assignment.due_date NULLS LAST, assignment.created_at DESC
                """, (row, index) -> completionRow(
                row.getObject("assignment_id", UUID.class),
                row.getObject("class_id", UUID.class),
                row.getString("class_name"),
                row.getString("book_title"),
                row.getObject("due_date", LocalDate.class),
                row.getInt("completed_students"),
                row.getInt("total_students")
        ), classId);
    }

    private List<AssignmentCompletionResponse> completionForTeacher(UUID teacherId) {
        return jdbcTemplate.query("""
                SELECT assignment.id AS assignment_id, classroom.id AS class_id, classroom.name AS class_name,
                       edition.title AS book_title, assignment.due_date,
                       COUNT(membership.student_id) AS total_students,
                       COUNT(membership.student_id) FILTER (
                           WHERE progress.status = 'COMPLETED'
                       ) AS completed_students
                FROM assignment
                JOIN school_class classroom ON classroom.id = assignment.class_id
                JOIN book_edition edition ON edition.id = assignment.edition_id
                LEFT JOIN class_membership membership
                  ON membership.class_id = assignment.class_id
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
                LEFT JOIN reading_progress progress
                  ON progress.student_id = membership.student_id
                 AND progress.book_id = edition.book_id
                WHERE classroom.teacher_id = ? AND classroom.archived_at IS NULL
                GROUP BY assignment.id, classroom.id, edition.title
                ORDER BY assignment.due_date NULLS LAST, assignment.created_at DESC
                """, (row, index) -> completionRow(
                row.getObject("assignment_id", UUID.class),
                row.getObject("class_id", UUID.class),
                row.getString("class_name"),
                row.getString("book_title"),
                row.getObject("due_date", LocalDate.class),
                row.getInt("completed_students"),
                row.getInt("total_students")
        ), teacherId);
    }

    private AssignmentCompletionResponse completionRow(
            UUID assignmentId,
            UUID classId,
            String className,
            String bookTitle,
            LocalDate dueDate,
            int completedStudents,
            int totalStudents
    ) {
        double rate = totalStudents == 0 ? 0 : Math.round(completedStudents * 1000.0 / totalStudents) / 10.0;
        return new AssignmentCompletionResponse(
                assignmentId, classId, className, bookTitle, dueDate,
                completedStudents, totalStudents, rate
        );
    }

    private List<DailyReadingTimeResponse> readingTimeTotals(UUID teacherId, UUID classId, int days) {
        LocalDate today = databaseToday();
        LocalDate startDate = today.minusDays(days - 1L);
        String scope = classId == null
                ? """
                  AND activity.student_id IN (
                      SELECT DISTINCT membership.student_id
                      FROM class_membership membership
                      JOIN school_class classroom ON classroom.id = membership.class_id
                      WHERE classroom.teacher_id = ? AND classroom.archived_at IS NULL
                  )
                  """
                : " AND activity.student_id IN (SELECT student_id FROM class_membership WHERE class_id = ?)";
        Object scopeId = classId == null ? teacherId : classId;
        Map<LocalDate, Long> totals = new HashMap<>();
        jdbcTemplate.query("""
                SELECT activity.activity_date, SUM(activity.seconds_spent) AS seconds
                FROM reading_activity activity
                WHERE activity.activity_date >= ?
                """ + scope + """
                GROUP BY activity.activity_date
                ORDER BY activity.activity_date
                """, row -> {
            totals.put(
                    row.getObject("activity_date", LocalDate.class),
                    row.getLong("seconds")
            );
        }, startDate, scopeId);
        List<DailyReadingTimeResponse> result = new ArrayList<>(days);
        for (int day = 0; day < days; day++) {
            LocalDate date = startDate.plusDays(day);
            result.add(new DailyReadingTimeResponse(date, totals.getOrDefault(date, 0L)));
        }
        return result;
    }

    private List<ReadingLevelDistributionResponse> readingLevelsForTeacher(UUID teacherId) {
        return jdbcTemplate.query("""
                SELECT COALESCE(level.reading_level, 'Unassessed') AS reading_level,
                       COUNT(*) AS student_count
                FROM (
                    SELECT DISTINCT membership.student_id
                    FROM class_membership membership
                    JOIN school_class classroom ON classroom.id = membership.class_id
                    WHERE classroom.teacher_id = ? AND classroom.archived_at IS NULL
                ) students
                LEFT JOIN LATERAL (
                    SELECT edition.reading_level
                    FROM reading_progress progress
                    JOIN book_edition edition ON edition.book_id = progress.book_id
                    WHERE progress.student_id = students.student_id
                      AND edition.status = 'PUBLISHED'
                    ORDER BY progress.updated_at DESC, edition.language_code
                    LIMIT 1
                ) level ON TRUE
                GROUP BY COALESCE(level.reading_level, 'Unassessed')
                ORDER BY reading_level
                """, (row, index) -> new ReadingLevelDistributionResponse(
                row.getString("reading_level"),
                row.getLong("student_count")
        ), teacherId);
    }

    private List<ReadingLevelDistributionResponse> readingLevelsForClass(UUID classId) {
        return jdbcTemplate.query("""
                SELECT COALESCE(level.reading_level, 'Unassessed') AS reading_level,
                       COUNT(*) AS student_count
                FROM class_membership membership
                LEFT JOIN LATERAL (
                    SELECT edition.reading_level
                    FROM reading_progress progress
                    JOIN book_edition edition ON edition.book_id = progress.book_id
                    WHERE progress.student_id = membership.student_id
                      AND edition.status = 'PUBLISHED'
                    ORDER BY progress.updated_at DESC, edition.language_code
                    LIMIT 1
                ) level ON TRUE
                WHERE membership.class_id = ?
                GROUP BY COALESCE(level.reading_level, 'Unassessed')
                ORDER BY reading_level
                """, (row, index) -> new ReadingLevelDistributionResponse(
                row.getString("reading_level"),
                row.getLong("student_count")
        ), classId);
    }

    private void validateAssignmentRequest(UUID classId, AssignmentWriteRequest request) {
        List<EditionRow> editions = jdbcTemplate.query("""
                SELECT edition.id
                FROM book_edition edition
                JOIN language ON language.code = edition.language_code AND language.enabled = TRUE
                WHERE edition.id = ? AND edition.status = 'PUBLISHED'
                """, (row, index) -> new EditionRow(row.getObject("id", UUID.class)), request.editionId());
        if (editions.isEmpty()) {
            throw new ApiException("BOOK_EDITION_NOT_FOUND", "book.edition_not_found", HttpStatus.NOT_FOUND);
        }
        if (request.studentIds() == null) {
            return;
        }
        if (request.studentIds().isEmpty() || new HashSet<>(request.studentIds()).size() != request.studentIds().size()) {
            throw new ApiException("INVALID_ASSIGNMENT_TARGET", "class.invalid_assignment_target", HttpStatus.BAD_REQUEST);
        }
        for (UUID studentId : request.studentIds()) {
            Integer count = jdbcTemplate.queryForObject("""
                    SELECT COUNT(*)
                    FROM class_membership membership
                    JOIN app_user student ON student.id = membership.student_id
                    WHERE membership.class_id = ? AND membership.student_id = ? AND student.role = 'STUDENT'
                    """, Integer.class, classId, studentId);
            if (count == null || count == 0) {
                throw new ApiException(
                        "INVALID_ASSIGNMENT_TARGET", "class.invalid_assignment_target", HttpStatus.BAD_REQUEST
                );
            }
        }
    }

    private void insertAssignmentTargets(UUID assignmentId, List<UUID> studentIds) {
        if (studentIds == null) {
            return;
        }
        for (UUID studentId : studentIds) {
            jdbcTemplate.update(
                    "INSERT INTO assignment_student(assignment_id, student_id) VALUES (?, ?)",
                    assignmentId,
                    studentId
            );
        }
    }

    private UserEntity requireTeacher(String email) {
        UserEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException("USER_NOT_FOUND", "error.not_found", HttpStatus.NOT_FOUND));
        if (user.getRole() != Role.TEACHER && user.getRole() != Role.ADMIN) {
            throw new ApiException("FORBIDDEN", "error.forbidden", HttpStatus.FORBIDDEN);
        }
        return user;
    }

    private UserEntity requireStudent(String email) {
        UserEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException("USER_NOT_FOUND", "error.not_found", HttpStatus.NOT_FOUND));
        if (user.getRole() != Role.STUDENT) {
            throw new ApiException("FORBIDDEN", "error.forbidden", HttpStatus.FORBIDDEN);
        }
        return user;
    }

    private void requireOwnedClass(UUID classId, UUID teacherId) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM school_class WHERE id = ? AND teacher_id = ?
                """, Integer.class, classId, teacherId);
        if (count == null || count == 0) {
            throw new ApiException("CLASS_NOT_FOUND", "class.not_found", HttpStatus.NOT_FOUND);
        }
    }

    private void requireActiveOwnedClass(UUID classId, UUID teacherId) {
        List<Timestamp> archivedAt = jdbcTemplate.query("""
                SELECT archived_at FROM school_class WHERE id = ? AND teacher_id = ?
                """, (row, index) -> row.getTimestamp("archived_at"), classId, teacherId);
        if (archivedAt.isEmpty()) {
            throw new ApiException("CLASS_NOT_FOUND", "class.not_found", HttpStatus.NOT_FOUND);
        }
        if (archivedAt.getFirst() != null) {
            throw new ApiException("CLASS_ARCHIVED", "class.archived", HttpStatus.CONFLICT);
        }
    }

    private String newJoinCode() {
        for (int attempt = 0; attempt < 8; attempt++) {
            StringBuilder code = new StringBuilder(8);
            for (int i = 0; i < 8; i++) {
                code.append(JOIN_CODE_ALPHABET.charAt(RANDOM.nextInt(JOIN_CODE_ALPHABET.length())));
            }
            Integer exists = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM school_class WHERE join_code = ?",
                    Integer.class,
                    code.toString()
            );
            if (exists != null && exists == 0) {
                return code.toString();
            }
        }
        throw new IllegalStateException("Unable to generate a unique classroom join code.");
    }

    private void validateReportDays(int days) {
        if (days != 7 && days != 30) {
            throw new ApiException("INVALID_REPORT_RANGE", "class.invalid_report_range", HttpStatus.BAD_REQUEST);
        }
    }

    private LocalDate databaseToday() {
        return jdbcTemplate.queryForObject("SELECT CURRENT_DATE", LocalDate.class);
    }

    private static String cleanNote(String note) {
        return note == null || note.isBlank() ? null : note.trim();
    }

    private static Instant timestampToInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private static void appendCsvRow(StringBuilder output, String... values) {
        for (int index = 0; index < values.length; index++) {
            if (index > 0) {
                output.append(',');
            }
            String value = values[index] == null ? "" : values[index];
            if (!value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0) {
                value = "'" + value;
            }
            output.append('"').append(value.replace("\"", "\"\"")).append('"');
        }
        output.append("\r\n");
    }

    private record AssignmentRaw(
            UUID assignmentId,
            UUID classId,
            UUID editionId,
            UUID bookId,
            String languageCode,
            LocalDate dueDate,
            String note,
            int completedStudents,
            int totalStudents,
            int maxQuizAttempts
    ) {
    }

    private record EditionRow(UUID id) {
    }

    private record JoinClassRow(UUID classId, String name, String teacherName) {
    }

    private record StudentRow(UUID studentId, String displayName, String email, LocalDate lastActivityDate) {
    }
}
