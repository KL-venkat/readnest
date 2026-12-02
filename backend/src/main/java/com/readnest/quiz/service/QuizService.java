package com.readnest.quiz.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.readnest.common.exception.ApiException;
import com.readnest.common.security.Role;
import com.readnest.gamification.event.GamificationEvent;
import com.readnest.quiz.dto.QuizAnswerResultResponse;
import com.readnest.quiz.dto.QuizAnswerWriteRequest;
import com.readnest.quiz.dto.QuizEditorQuestionResponse;
import com.readnest.quiz.dto.QuizEditorResponse;
import com.readnest.quiz.dto.QuizQuestionType;
import com.readnest.quiz.dto.QuizQuestionWriteRequest;
import com.readnest.quiz.dto.QuizTranslationWriteRequest;
import com.readnest.quiz.dto.QuizWriteRequest;
import com.readnest.quiz.dto.StartQuizAttemptRequest;
import com.readnest.quiz.dto.StudentQuizCatalogItemResponse;
import com.readnest.quiz.dto.StudentQuizAttemptResponse;
import com.readnest.quiz.dto.StudentQuizQuestionResponse;
import com.readnest.quiz.dto.StudentQuizResponse;
import com.readnest.quiz.dto.SubmitQuizAttemptRequest;
import com.readnest.quiz.dto.TeacherQuizResultResponse;
import com.readnest.user.entity.UserEntity;
import com.readnest.user.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class QuizService {
    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {
    };

    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    public QuizService(
            JdbcTemplate jdbcTemplate,
            UserRepository userRepository,
            ObjectMapper objectMapper,
            ApplicationEventPublisher eventPublisher
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public StudentQuizResponse studentQuizForBook(
            UUID bookId,
            UUID requestedAssignmentId,
            String requestedLanguage,
            String email
    ) {
        UserEntity student = requireStudent(email);
        QuizRow quiz = quizForBook(bookId);
        AssignmentLimit assignment = resolveAssignment(
                quiz.bookId(), student.getId(), requestedAssignmentId, false
        );
        String language = resolveLanguage(quiz.id(), normalizeLanguage(requestedLanguage));
        Integer remaining = assignment == null ? null : Math.max(0, assignment.maxAttempts() - assignment.usedAttempts());
        int questionCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM quiz_question WHERE quiz_id = ?",
                Integer.class,
                quiz.id()
        );
        String normalizedRequest = normalizeLanguage(requestedLanguage);
        return new StudentQuizResponse(
                quiz.id(),
                quiz.bookId(),
                assignment == null ? null : assignment.assignmentId(),
                normalizedRequest,
                language,
                !language.equals(normalizedRequest),
                questionCount,
                remaining
        );
    }

    @Transactional(readOnly = true)
    public List<StudentQuizCatalogItemResponse> studentQuizCatalog(String requestedLanguage, String email) {
        requireStudent(email);
        String language = normalizeLanguage(requestedLanguage);
        List<UUID> bookIds = jdbcTemplate.query("""
                SELECT quiz.book_id
                FROM quiz
                WHERE EXISTS (
                    SELECT 1 FROM quiz_question question WHERE question.quiz_id = quiz.id
                )
                AND EXISTS (
                    SELECT 1 FROM book_edition edition
                    WHERE edition.book_id = quiz.book_id AND edition.status = 'PUBLISHED'
                )
                ORDER BY (
                    SELECT title FROM book_edition edition
                    WHERE edition.book_id = quiz.book_id AND edition.status = 'PUBLISHED'
                    ORDER BY CASE WHEN edition.language_code = ? THEN 0
                                  WHEN edition.language_code = 'en' THEN 1 ELSE 2 END,
                             edition.language_code
                    LIMIT 1
                )
                """, (row, index) -> row.getObject(1, UUID.class), language);
        return bookIds.stream().map(bookId -> {
            StudentQuizResponse quiz = studentQuizForBook(bookId, null, language, email);
            return new StudentQuizCatalogItemResponse(
                    quiz.quizId(),
                    bookId,
                    localizedBookTitle(bookId, language),
                    quiz.languageUsed(),
                    quiz.fellBackToEnglish(),
                    quiz.assignmentId(),
                    quiz.questionCount(),
                    quiz.attemptsRemaining()
            );
        }).toList();
    }

    @Transactional
    public StudentQuizAttemptResponse startAttempt(
            UUID quizId,
            StartQuizAttemptRequest request,
            String requestedLanguage,
            String email
    ) {
        UserEntity student = requireStudent(email);
        QuizRow quiz = quizById(quizId);
        AssignmentLimit assignment = resolveAssignment(
                quiz.bookId(), student.getId(), request.assignmentId(), false
        );
        if (assignment != null) assignment = lockAndCheckAttemptLimit(assignment, student.getId());

        String language = resolveLanguage(quizId, normalizeLanguage(requestedLanguage));
        UUID attemptId = jdbcTemplate.queryForObject("""
                INSERT INTO quiz_attempt(quiz_id, student_id, assignment_id, language_used)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """, UUID.class, quizId, student.getId(),
                assignment == null ? null : assignment.assignmentId(), language);
        List<CanonicalQuestion> questions = canonicalQuestions(quizId, language);
        for (CanonicalQuestion question : questions) {
            jdbcTemplate.update("""
                    INSERT INTO quiz_attempt_question(
                        attempt_id, question_id, question_type, question_text, explanation,
                        options, correct_option_index, sort_order
                    )
                    VALUES (?, ?, ?, ?, ?, ?::jsonb, ?, ?)
                    """, attemptId, question.id(), question.type().name(), question.text(),
                    question.explanation(), writeJson(question.options()), question.correctOptionIndex(),
                    question.sortOrder());
        }
        return new StudentQuizAttemptResponse(
                attemptId,
                quizId,
                language,
                false,
                null,
                null,
                questions.stream().map(CanonicalQuestion::studentQuestion).toList(),
                List.of(),
                List.of()
        );
    }

    @Transactional(readOnly = true)
    public StudentQuizAttemptResponse attempt(UUID attemptId, String email) {
        UserEntity student = requireStudent(email);
        AttemptHeader attempt = attemptHeader(attemptId, student.getId(), false);
        if (attempt.completed()) return completedAttempt(attempt, List.of());
        List<StudentQuizQuestionResponse> questions = snapshotQuestions(attemptId);
        return new StudentQuizAttemptResponse(
                attemptId,
                attempt.quizId(),
                attempt.languageUsed(),
                false,
                null,
                null,
                questions,
                List.of(),
                List.of()
        );
    }

    @Transactional
    public StudentQuizAttemptResponse submitAttempt(
            UUID attemptId,
            SubmitQuizAttemptRequest request,
            String email
    ) {
        UserEntity student = requireStudent(email);
        AttemptHeader attempt = attemptHeader(attemptId, student.getId(), true);
        if (attempt.completed()) {
            throw new ApiException("QUIZ_ATTEMPT_COMPLETED", "quiz.attempt_completed", HttpStatus.CONFLICT);
        }
        List<SnapshotQuestion> questions = snapshotRows(attemptId);
        Map<UUID, QuizAnswerWriteRequest> answers = new HashMap<>();
        for (QuizAnswerWriteRequest answer : request.answers()) {
            if (answers.putIfAbsent(answer.questionId(), answer) != null) {
                throw invalidAnswers();
            }
        }
        if (answers.size() != questions.size()
                || !answers.keySet().equals(questions.stream().map(SnapshotQuestion::id).collect(java.util.stream.Collectors.toSet()))) {
            throw invalidAnswers();
        }

        int correctCount = 0;
        for (SnapshotQuestion question : questions) {
            int selected = answers.get(question.id()).selectedOptionIndex();
            if (selected >= question.options().size()) throw invalidAnswers();
            boolean correct = selected == question.correctOptionIndex();
            if (correct) correctCount++;
            jdbcTemplate.update("""
                    INSERT INTO quiz_attempt_answer(attempt_id, question_id, selected_option_index, is_correct)
                    VALUES (?, ?, ?, ?)
                    """, attemptId, question.id(), selected, correct);
        }
        BigDecimal score = BigDecimal.valueOf(correctCount * 100.0 / questions.size())
                .setScale(2, RoundingMode.HALF_UP);
        jdbcTemplate.update("""
                UPDATE quiz_attempt
                SET score = ?,
                    completed_at = CURRENT_TIMESTAMP,
                    time_taken_seconds = GREATEST(
                        0,
                        FLOOR(EXTRACT(EPOCH FROM (CURRENT_TIMESTAMP - started_at)))::INTEGER
                    )
                WHERE id = ?
                """, score, attemptId);

        GamificationEvent event = new GamificationEvent(student.getId());
        eventPublisher.publishEvent(event);
        AttemptHeader completed = attemptHeader(attemptId, student.getId(), false);
        return completedAttempt(completed, event.newlyEarnedBadgeCodes());
    }

    @Transactional(readOnly = true)
    public QuizEditorResponse teacherEditor(UUID classId, UUID bookId, String email) {
        UserEntity teacher = requireTeacher(email);
        requireAssignedBook(classId, bookId, teacher.getId());
        List<UUID> quizIds = jdbcTemplate.query(
                "SELECT id FROM quiz WHERE book_id = ?",
                (row, index) -> row.getObject(1, UUID.class),
                bookId
        );
        return quizIds.isEmpty()
                ? new QuizEditorResponse(null, bookId, bookTitle(bookId), List.of())
                : editorResponse(quizIds.getFirst());
    }

    @Transactional
    public QuizEditorResponse createTeacherQuiz(UUID classId, QuizWriteRequest request, String email) {
        UserEntity teacher = requireTeacher(email);
        UUID bookId = requireAssignedEdition(classId, request.editionId(), teacher.getId());
        if (quizIdForBook(bookId) != null) {
            throw new ApiException("QUIZ_ALREADY_EXISTS", "quiz.already_exists", HttpStatus.CONFLICT);
        }
        return editorResponse(createQuiz(bookId, request));
    }

    @Transactional
    public QuizEditorResponse updateTeacherQuiz(
            UUID classId,
            UUID quizId,
            QuizWriteRequest request,
            String email
    ) {
        UserEntity teacher = requireTeacher(email);
        UUID assignedBookId = requireAssignedEdition(classId, request.editionId(), teacher.getId());
        QuizRow quiz = quizById(quizId);
        if (!quiz.bookId().equals(assignedBookId)) {
            throw new ApiException("QUIZ_NOT_FOUND", "quiz.not_found", HttpStatus.NOT_FOUND);
        }
        replaceQuestions(quizId, request.questions());
        return editorResponse(quizId);
    }

    @Transactional(readOnly = true)
    public List<TeacherQuizResultResponse> classResults(UUID classId, String email) {
        UserEntity teacher = requireTeacher(email);
        requireOwnedClass(classId, teacher.getId());
        return jdbcTemplate.query("""
                SELECT attempt.id AS attempt_id, attempt.student_id, student.display_name,
                       attempt.quiz_id, edition.title AS book_title, attempt.score,
                       attempt.time_taken_seconds, attempt.completed_at
                FROM quiz_attempt attempt
                JOIN app_user student ON student.id = attempt.student_id
                JOIN quiz ON quiz.id = attempt.quiz_id
                JOIN LATERAL (
                    SELECT title FROM book_edition
                    WHERE book_id = quiz.book_id AND status = 'PUBLISHED'
                    ORDER BY CASE WHEN language_code = 'en' THEN 0 ELSE 1 END, language_code
                    LIMIT 1
                ) edition ON TRUE
                WHERE attempt.completed_at IS NOT NULL
                  AND EXISTS (
                      SELECT 1
                      FROM assignment
                      JOIN book_edition assigned_edition ON assigned_edition.id = assignment.edition_id
                      LEFT JOIN assignment_student target
                        ON target.assignment_id = assignment.id AND target.student_id = attempt.student_id
                      WHERE assignment.class_id = ?
                        AND assigned_edition.book_id = quiz.book_id
                        AND (attempt.assignment_id IS NULL OR attempt.assignment_id = assignment.id)
                        AND (
                            NOT EXISTS (
                                SELECT 1 FROM assignment_student selected
                                WHERE selected.assignment_id = assignment.id
                            )
                            OR target.student_id IS NOT NULL
                        )
                  )
                ORDER BY attempt.completed_at DESC
                """, (row, index) -> new TeacherQuizResultResponse(
                row.getObject("attempt_id", UUID.class),
                row.getObject("student_id", UUID.class),
                row.getString("display_name"),
                row.getObject("quiz_id", UUID.class),
                row.getString("book_title"),
                row.getBigDecimal("score"),
                (Integer) row.getObject("time_taken_seconds"),
                timestampToInstant(row.getTimestamp("completed_at"))
        ), classId);
    }

    @Transactional(readOnly = true)
    public List<QuizEditorResponse> adminQuizzes(String email) {
        requireAdmin(email);
        List<UUID> ids = jdbcTemplate.query(
                "SELECT id FROM quiz ORDER BY created_at DESC",
                (row, index) -> row.getObject(1, UUID.class)
        );
        return ids.stream().map(this::editorResponse).toList();
    }

    @Transactional(readOnly = true)
    public QuizEditorResponse adminQuiz(UUID quizId, String email) {
        requireAdmin(email);
        return editorResponse(quizId);
    }

    @Transactional
    public QuizEditorResponse createAdminQuiz(QuizWriteRequest request, String email) {
        requireAdmin(email);
        UUID bookId = publishedBookForEdition(request.editionId());
        if (quizIdForBook(bookId) != null) {
            throw new ApiException("QUIZ_ALREADY_EXISTS", "quiz.already_exists", HttpStatus.CONFLICT);
        }
        return editorResponse(createQuiz(bookId, request));
    }

    @Transactional
    public QuizEditorResponse updateAdminQuiz(UUID quizId, QuizWriteRequest request, String email) {
        requireAdmin(email);
        QuizRow quiz = quizById(quizId);
        UUID bookId = publishedBookForEdition(request.editionId());
        if (!quiz.bookId().equals(bookId)) {
            Integer collision = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM quiz WHERE book_id = ? AND id <> ?",
                    Integer.class,
                    bookId,
                    quizId
            );
            if (collision != null && collision > 0) {
                throw new ApiException("QUIZ_ALREADY_EXISTS", "quiz.already_exists", HttpStatus.CONFLICT);
            }
            jdbcTemplate.update("UPDATE quiz SET book_id = ? WHERE id = ?", bookId, quizId);
        }
        replaceQuestions(quizId, request.questions());
        return editorResponse(quizId);
    }

    @Transactional
    public void deleteAdminQuiz(UUID quizId, String email) {
        requireAdmin(email);
        if (jdbcTemplate.update("DELETE FROM quiz WHERE id = ?", quizId) == 0) {
            throw quizNotFound();
        }
    }

    private UUID createQuiz(UUID bookId, QuizWriteRequest request) {
        validateQuestions(request.questions());
        UUID quizId = jdbcTemplate.queryForObject(
                "INSERT INTO quiz(book_id) VALUES (?) RETURNING id",
                UUID.class,
                bookId
        );
        replaceQuestions(quizId, request.questions());
        return quizId;
    }

    private void replaceQuestions(UUID quizId, List<QuizQuestionWriteRequest> questions) {
        validateQuestions(questions);
        jdbcTemplate.update("DELETE FROM quiz_question WHERE quiz_id = ?", quizId);
        for (QuizQuestionWriteRequest question : questions.stream()
                .sorted(java.util.Comparator.comparingInt(QuizQuestionWriteRequest::sortOrder)).toList()) {
            UUID questionId = UUID.randomUUID();
            jdbcTemplate.update("""
                    INSERT INTO quiz_question(id, quiz_id, question_type, correct_option_index, sort_order)
                    VALUES (?, ?, ?, ?, ?)
                    """, questionId, quizId, question.type().name(), question.correctOptionIndex(), question.sortOrder());
            question.translations().entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .forEach(entry -> jdbcTemplate.update("""
                            INSERT INTO quiz_question_translation(
                                question_id, language_code, question_text, explanation, options
                            )
                            VALUES (?, ?, ?, ?, ?::jsonb)
                            """, questionId, entry.getKey(), entry.getValue().questionText(),
                            entry.getValue().explanation(), writeJson(entry.getValue().options())));
        }
        jdbcTemplate.update("UPDATE quiz SET updated_at = CURRENT_TIMESTAMP WHERE id = ?", quizId);
    }

    private void validateQuestions(List<QuizQuestionWriteRequest> questions) {
        if (questions.isEmpty()) throw invalidQuiz();
        Set<Integer> sortOrders = new HashSet<>();
        Set<String> supportedLanguages = Set.copyOf(jdbcTemplate.query(
                "SELECT code FROM language WHERE enabled = TRUE",
                (row, index) -> row.getString(1)
        ));
        for (QuizQuestionWriteRequest question : questions) {
            if (!sortOrders.add(question.sortOrder())) throw invalidQuiz();
            if (!question.translations().containsKey("en")) throw invalidQuiz();
            if (!supportedLanguages.containsAll(question.translations().keySet())) throw invalidQuiz();
            int optionCount = question.translations().get("en").options().size();
            if (question.type() == QuizQuestionType.TRUE_FALSE && optionCount != 2) throw invalidQuiz();
            if (question.type() == QuizQuestionType.MULTIPLE_CHOICE && (optionCount < 2 || optionCount > 6)) {
                throw invalidQuiz();
            }
            if (question.correctOptionIndex() >= optionCount) throw invalidQuiz();
            if (question.translations().values().stream().anyMatch(t -> t.options().size() != optionCount)) {
                throw invalidQuiz();
            }
        }
    }

    private QuizEditorResponse editorResponse(UUID quizId) {
        QuizRow quiz = quizById(quizId);
        List<QuizEditorQuestionResponse> questions = jdbcTemplate.query("""
                SELECT id, question_type, correct_option_index, sort_order
                FROM quiz_question
                WHERE quiz_id = ?
                ORDER BY sort_order
                """, (row, index) -> {
            UUID questionId = row.getObject("id", UUID.class);
            Map<String, QuizTranslationWriteRequest> translations = new HashMap<>();
            jdbcTemplate.query("""
                    SELECT language_code, question_text, explanation, options
                    FROM quiz_question_translation WHERE question_id = ?
                    """, translation -> {
                translations.put(
                        translation.getString("language_code"),
                        new QuizTranslationWriteRequest(
                                translation.getString("question_text"),
                                translation.getString("explanation"),
                                readStringList(translation.getString("options"))
                        )
                );
            }, questionId);
            return new QuizEditorQuestionResponse(
                    questionId,
                    QuizQuestionType.valueOf(row.getString("question_type")),
                    row.getInt("correct_option_index"),
                    row.getInt("sort_order"),
                    Map.copyOf(translations)
            );
        }, quizId);
        return new QuizEditorResponse(quizId, quiz.bookId(), bookTitle(quiz.bookId()), questions);
    }

    private List<CanonicalQuestion> canonicalQuestions(UUID quizId, String language) {
        return jdbcTemplate.query("""
                SELECT question.id, question.question_type, question.correct_option_index,
                       question.sort_order, translation.question_text, translation.explanation,
                       translation.options
                FROM quiz_question question
                JOIN quiz_question_translation translation
                  ON translation.question_id = question.id AND translation.language_code = ?
                WHERE question.quiz_id = ?
                ORDER BY question.sort_order
                """, (row, index) -> new CanonicalQuestion(
                row.getObject("id", UUID.class),
                QuizQuestionType.valueOf(row.getString("question_type")),
                row.getInt("correct_option_index"),
                row.getInt("sort_order"),
                row.getString("question_text"),
                row.getString("explanation"),
                readStringList(row.getString("options"))
        ), language, quizId);
    }

    private String resolveLanguage(UUID quizId, String requestedLanguage) {
        Integer incompleteQuestions = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM quiz_question question
                LEFT JOIN quiz_question_translation translation
                  ON translation.question_id = question.id AND translation.language_code = ?
                WHERE question.quiz_id = ? AND translation.question_id IS NULL
                """, Integer.class, requestedLanguage, quizId);
        return incompleteQuestions != null && incompleteQuestions == 0 ? requestedLanguage : "en";
    }

    private String normalizeLanguage(String language) {
        if (language == null || language.isBlank()) return "en";
        String firstLanguage = language.split(",", 2)[0].split(";", 2)[0].trim();
        String normalized = firstLanguage.split("-", 2)[0].toLowerCase(java.util.Locale.ROOT);
        Integer supported = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM language WHERE code = ? AND enabled = TRUE",
                Integer.class,
                normalized
        );
        return supported != null && supported > 0 ? normalized : "en";
    }

    private AssignmentLimit resolveAssignment(
            UUID bookId,
            UUID studentId,
            UUID requestedAssignmentId,
            boolean enforceLimit
    ) {
        List<AssignmentLimit> assignments = jdbcTemplate.query("""
                SELECT assignment.id, assignment.max_quiz_attempts,
                       COUNT(attempt.id) AS used_attempts
                FROM assignment
                JOIN class_membership membership ON membership.class_id = assignment.class_id
                JOIN book_edition edition ON edition.id = assignment.edition_id
                LEFT JOIN assignment_student target
                  ON target.assignment_id = assignment.id AND target.student_id = membership.student_id
                LEFT JOIN quiz_attempt attempt
                  ON attempt.assignment_id = assignment.id AND attempt.student_id = membership.student_id
                WHERE membership.student_id = ? AND edition.book_id = ?
                  AND (?::uuid IS NULL OR assignment.id = ?::uuid)
                  AND (
                      NOT EXISTS (
                          SELECT 1 FROM assignment_student selected
                          WHERE selected.assignment_id = assignment.id
                      )
                      OR target.student_id IS NOT NULL
                  )
                GROUP BY assignment.id
                ORDER BY (COUNT(attempt.id) >= assignment.max_quiz_attempts), assignment.due_date NULLS LAST,
                         assignment.created_at DESC
                """, (row, index) -> new AssignmentLimit(
                row.getObject("id", UUID.class),
                row.getInt("max_quiz_attempts"),
                row.getInt("used_attempts")
        ), studentId, bookId, requestedAssignmentId, requestedAssignmentId);
        if (requestedAssignmentId != null && assignments.isEmpty()) {
            throw new ApiException("QUIZ_ASSIGNMENT_NOT_FOUND", "quiz.assignment_not_found", HttpStatus.NOT_FOUND);
        }
        if (assignments.isEmpty()) return null;
        AssignmentLimit assignment = assignments.getFirst();
        if (enforceLimit && assignment.usedAttempts() >= assignment.maxAttempts()) {
            throw new ApiException("QUIZ_ATTEMPTS_EXHAUSTED", "quiz.attempts_exhausted", HttpStatus.CONFLICT);
        }
        return assignment;
    }

    private AssignmentLimit lockAndCheckAttemptLimit(AssignmentLimit assignment, UUID studentId) {
        List<Integer> currentLimits = jdbcTemplate.query("""
                SELECT max_quiz_attempts FROM assignment WHERE id = ? FOR UPDATE
                """, (row, index) -> row.getInt(1), assignment.assignmentId());
        if (currentLimits.isEmpty()) {
            throw new ApiException("QUIZ_ASSIGNMENT_NOT_FOUND", "quiz.assignment_not_found", HttpStatus.NOT_FOUND);
        }
        int usedAttempts = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM quiz_attempt WHERE assignment_id = ? AND student_id = ?
                """, Integer.class, assignment.assignmentId(), studentId);
        int maximum = currentLimits.getFirst();
        if (usedAttempts >= maximum) {
            throw new ApiException("QUIZ_ATTEMPTS_EXHAUSTED", "quiz.attempts_exhausted", HttpStatus.CONFLICT);
        }
        return new AssignmentLimit(assignment.assignmentId(), maximum, usedAttempts);
    }

    private AttemptHeader attemptHeader(UUID attemptId, UUID studentId, boolean lock) {
        String sql = """
                SELECT id, quiz_id, language_used, completed_at, score, time_taken_seconds
                FROM quiz_attempt WHERE id = ? AND student_id = ?
                """ + (lock ? " FOR UPDATE" : "");
        List<AttemptHeader> rows = jdbcTemplate.query(sql, (row, index) -> new AttemptHeader(
                row.getObject("id", UUID.class),
                row.getObject("quiz_id", UUID.class),
                row.getString("language_used"),
                row.getTimestamp("completed_at") != null,
                row.getBigDecimal("score"),
                (Integer) row.getObject("time_taken_seconds")
        ), attemptId, studentId);
        if (rows.isEmpty()) {
            throw new ApiException("QUIZ_ATTEMPT_NOT_FOUND", "quiz.attempt_not_found", HttpStatus.NOT_FOUND);
        }
        return rows.getFirst();
    }

    private List<StudentQuizQuestionResponse> snapshotQuestions(UUID attemptId) {
        return snapshotRows(attemptId).stream().map(SnapshotQuestion::studentQuestion).toList();
    }

    private List<SnapshotQuestion> snapshotRows(UUID attemptId) {
        return jdbcTemplate.query("""
                SELECT question_id, question_type, question_text, explanation, options,
                       correct_option_index, sort_order
                FROM quiz_attempt_question
                WHERE attempt_id = ?
                ORDER BY sort_order
                """, (row, index) -> new SnapshotQuestion(
                row.getObject("question_id", UUID.class),
                QuizQuestionType.valueOf(row.getString("question_type")),
                row.getString("question_text"),
                row.getString("explanation"),
                readStringList(row.getString("options")),
                row.getInt("correct_option_index"),
                row.getInt("sort_order")
        ), attemptId);
    }

    private StudentQuizAttemptResponse completedAttempt(AttemptHeader attempt, List<String> newBadges) {
        List<QuizAnswerResultResponse> results = jdbcTemplate.query("""
                SELECT question.question_id, question.question_type, question.question_text,
                       question.options, answer.selected_option_index, question.correct_option_index,
                       answer.is_correct, question.explanation, question.sort_order
                FROM quiz_attempt_question question
                JOIN quiz_attempt_answer answer
                  ON answer.attempt_id = question.attempt_id AND answer.question_id = question.question_id
                WHERE question.attempt_id = ?
                ORDER BY question.sort_order
                """, (row, index) -> new QuizAnswerResultResponse(
                row.getObject("question_id", UUID.class),
                QuizQuestionType.valueOf(row.getString("question_type")),
                row.getString("question_text"),
                readStringList(row.getString("options")),
                row.getInt("selected_option_index"),
                row.getInt("correct_option_index"),
                row.getBoolean("is_correct"),
                row.getString("explanation"),
                row.getInt("sort_order")
        ), attempt.attemptId());
        return new StudentQuizAttemptResponse(
                attempt.attemptId(),
                attempt.quizId(),
                attempt.languageUsed(),
                true,
                attempt.score(),
                attempt.timeTakenSeconds(),
                List.of(),
                results,
                newBadges
        );
    }

    private UUID requireAssignedEdition(UUID classId, UUID editionId, UUID teacherId) {
        List<UUID> bookIds = jdbcTemplate.query("""
                SELECT edition.book_id
                FROM school_class classroom
                JOIN assignment ON assignment.class_id = classroom.id
                JOIN book_edition assigned_edition ON assigned_edition.id = assignment.edition_id
                JOIN book_edition edition ON edition.id = ?
                WHERE classroom.id = ? AND classroom.teacher_id = ?
                  AND classroom.archived_at IS NULL
                  AND assigned_edition.book_id = edition.book_id
                  AND edition.status = 'PUBLISHED'
                LIMIT 1
                """, (row, index) -> row.getObject(1, UUID.class), editionId, classId, teacherId);
        if (bookIds.isEmpty()) {
            throw new ApiException("BOOK_NOT_ASSIGNED_TO_CLASS", "quiz.book_not_assigned", HttpStatus.NOT_FOUND);
        }
        return bookIds.getFirst();
    }

    private void requireAssignedBook(UUID classId, UUID bookId, UUID teacherId) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM school_class classroom
                JOIN assignment ON assignment.class_id = classroom.id
                JOIN book_edition edition ON edition.id = assignment.edition_id
                WHERE classroom.id = ? AND classroom.teacher_id = ?
                  AND classroom.archived_at IS NULL AND edition.book_id = ?
                """, Integer.class, classId, teacherId, bookId);
        if (count == null || count == 0) {
            throw new ApiException("BOOK_NOT_ASSIGNED_TO_CLASS", "quiz.book_not_assigned", HttpStatus.NOT_FOUND);
        }
    }

    private UUID publishedBookForEdition(UUID editionId) {
        List<UUID> ids = jdbcTemplate.query("""
                SELECT book_id FROM book_edition WHERE id = ? AND status = 'PUBLISHED'
                """, (row, index) -> row.getObject(1, UUID.class), editionId);
        if (ids.isEmpty()) {
            throw new ApiException("BOOK_EDITION_NOT_FOUND", "book.edition_not_found", HttpStatus.NOT_FOUND);
        }
        return ids.getFirst();
    }

    private String bookTitle(UUID bookId) {
        return jdbcTemplate.query("""
                SELECT title FROM book_edition
                WHERE book_id = ? AND status = 'PUBLISHED'
                ORDER BY CASE WHEN language_code = 'en' THEN 0 ELSE 1 END, language_code
                LIMIT 1
                """, row -> row.next() ? row.getString("title") : "", bookId);
    }

    private String localizedBookTitle(UUID bookId, String language) {
        return jdbcTemplate.query("""
                SELECT title FROM book_edition
                WHERE book_id = ? AND status = 'PUBLISHED'
                ORDER BY CASE WHEN language_code = ? THEN 0
                              WHEN language_code = 'en' THEN 1 ELSE 2 END,
                         language_code
                LIMIT 1
                """, row -> row.next() ? row.getString("title") : "", bookId, language);
    }

    private QuizRow quizForBook(UUID bookId) {
        UUID quizId = quizIdForBook(bookId);
        if (quizId == null) throw quizNotFound();
        return quizById(quizId);
    }

    private UUID quizIdForBook(UUID bookId) {
        List<UUID> ids = jdbcTemplate.query(
                "SELECT id FROM quiz WHERE book_id = ?",
                (row, index) -> row.getObject(1, UUID.class),
                bookId
        );
        return ids.isEmpty() ? null : ids.getFirst();
    }

    private QuizRow quizById(UUID quizId) {
        List<QuizRow> rows = jdbcTemplate.query(
                "SELECT id, book_id FROM quiz WHERE id = ?",
                (row, index) -> new QuizRow(
                        row.getObject("id", UUID.class),
                        row.getObject("book_id", UUID.class)
                ),
                quizId
        );
        if (rows.isEmpty()) throw quizNotFound();
        return rows.getFirst();
    }

    private void requireOwnedClass(UUID classId, UUID teacherId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM school_class WHERE id = ? AND teacher_id = ?",
                Integer.class,
                classId,
                teacherId
        );
        if (count == null || count == 0) {
            throw new ApiException("CLASS_NOT_FOUND", "class.not_found", HttpStatus.NOT_FOUND);
        }
    }

    private UserEntity requireStudent(String email) {
        UserEntity user = findUser(email);
        if (user.getRole() != Role.STUDENT) {
            throw new ApiException("FORBIDDEN", "error.forbidden", HttpStatus.FORBIDDEN);
        }
        return user;
    }

    private UserEntity requireTeacher(String email) {
        UserEntity user = findUser(email);
        if (user.getRole() != Role.TEACHER && user.getRole() != Role.ADMIN) {
            throw new ApiException("FORBIDDEN", "error.forbidden", HttpStatus.FORBIDDEN);
        }
        return user;
    }

    private void requireAdmin(String email) {
        if (findUser(email).getRole() != Role.ADMIN) {
            throw new ApiException("FORBIDDEN", "error.forbidden", HttpStatus.FORBIDDEN);
        }
    }

    private UserEntity findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException("USER_NOT_FOUND", "error.not_found", HttpStatus.NOT_FOUND));
    }

    private ApiException invalidQuiz() {
        return new ApiException("INVALID_QUIZ", "quiz.invalid", HttpStatus.BAD_REQUEST);
    }

    private ApiException invalidAnswers() {
        return new ApiException("INVALID_QUIZ_ANSWERS", "quiz.invalid_answers", HttpStatus.BAD_REQUEST);
    }

    private ApiException quizNotFound() {
        return new ApiException("QUIZ_NOT_FOUND", "quiz.not_found", HttpStatus.NOT_FOUND);
    }

    private String writeJson(List<String> strings) {
        try {
            return objectMapper.writeValueAsString(strings);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Could not encode quiz options.", error);
        }
    }

    private List<String> readStringList(String json) {
        try {
            return objectMapper.readValue(json, STRING_LIST);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Quiz options are not valid JSON.", error);
        }
    }

    private static Instant timestampToInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private record QuizRow(UUID id, UUID bookId) {
    }

    private record AssignmentLimit(UUID assignmentId, int maxAttempts, int usedAttempts) {
    }

    private record CanonicalQuestion(
            UUID id,
            QuizQuestionType type,
            int correctOptionIndex,
            int sortOrder,
            String text,
            String explanation,
            List<String> options
    ) {
        private StudentQuizQuestionResponse studentQuestion() {
            return new StudentQuizQuestionResponse(id, type, text, options, sortOrder);
        }
    }

    private record SnapshotQuestion(
            UUID id,
            QuizQuestionType type,
            String text,
            String explanation,
            List<String> options,
            int correctOptionIndex,
            int sortOrder
    ) {
        private StudentQuizQuestionResponse studentQuestion() {
            return new StudentQuizQuestionResponse(id, type, text, options, sortOrder);
        }
    }

    private record AttemptHeader(
            UUID attemptId,
            UUID quizId,
            String languageUsed,
            boolean completed,
            BigDecimal score,
            Integer timeTakenSeconds
    ) {
    }
}
