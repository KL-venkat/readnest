package com.readnest.teacher.service;

import com.readnest.common.security.Role;
import com.readnest.user.entity.UserEntity;
import com.readnest.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
@ConditionalOnProperty(prefix = "readnest", name = "seed-demo-data", havingValue = "true")
@Order(1)
public class TeacherDemoDataInitializer implements ApplicationRunner {
    private static final String JOIN_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;
    private final String demoPassword;

    public TeacherDemoDataInitializer(
            JdbcTemplate jdbcTemplate,
            UserRepository userRepository,
            @Value("${readnest.demo-user-password:}") String demoPassword
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.userRepository = userRepository;
        this.demoPassword = demoPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (demoPassword.isBlank()) {
            return;
        }

        UserEntity teacher = user("teacher@readnest.test", Role.TEACHER);
        List<UserEntity> students = new ArrayList<>();
        for (int number = 1; number <= 10; number++) {
            students.add(user("student%02d@readnest.test".formatted(number), Role.STUDENT));
        }

        UUID mapleClass = findOrCreateClass(teacher.getId(), "Maple Readers");
        UUID riverClass = findOrCreateClass(teacher.getId(), "River Readers");
        addMembers(mapleClass, students.subList(0, 6));
        addMembers(riverClass, students.subList(4, 10));
        LocalDate today = jdbcTemplate.queryForObject("SELECT CURRENT_DATE", LocalDate.class);

        BookSeed seedWalk = book("seed-long-walk");
        BookSeed moonBell = book("moon-bell");
        BookSeed hummingGarden = book("humming-garden");
        BookSeed blueKite = book("blue-kite");
        BookSeed parcelWind = book("parcel-wind");
        BookSeed riverLibrary = book("river-library");

        createAssignment(
                mapleClass, teacher.getId(), seedWalk, today.minusDays(3),
                "Demo data: Maple readers - Seed's Long Walk", null
        );
        createAssignment(
                mapleClass, teacher.getId(), moonBell, today.plusDays(5),
                "Demo data: Maple readers - Moon Bell", students.subList(1, 4)
        );
        createAssignment(
                riverClass, teacher.getId(), hummingGarden, today.plusDays(4),
                "Demo data: River readers - Humming Garden", null
        );
        createAssignment(
                riverClass, teacher.getId(), blueKite, null,
                "Demo data: River readers - Blue Kite", students.subList(7, 10)
        );

        seedReadingHistory(today, List.of(
                new StudentProgress(students.get(0), seedWalk, "COMPLETED", 520),
                new StudentProgress(students.get(1), seedWalk, "IN_PROGRESS", 160),
                new StudentProgress(students.get(1), moonBell, "COMPLETED", 470),
                new StudentProgress(students.get(2), moonBell, "IN_PROGRESS", 120),
                new StudentProgress(students.get(3), parcelWind, "COMPLETED", 380),
                new StudentProgress(students.get(4), hummingGarden, "COMPLETED", 610),
                new StudentProgress(students.get(5), hummingGarden, "IN_PROGRESS", 210),
                new StudentProgress(students.get(6), hummingGarden, "IN_PROGRESS", 175),
                new StudentProgress(students.get(7), blueKite, "IN_PROGRESS", 95),
                new StudentProgress(students.get(8), blueKite, "COMPLETED", 440),
                new StudentProgress(students.get(9), riverLibrary, "IN_PROGRESS", 145)
        ));
    }

    private UserEntity user(String email, Role expectedRole) {
        UserEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new IllegalStateException("Demo account was not initialized: " + email));
        if (user.getRole() != expectedRole) {
            throw new IllegalStateException("Demo account has an unexpected role: " + email);
        }
        return user;
    }

    private UUID findOrCreateClass(UUID teacherId, String name) {
        List<UUID> existing = jdbcTemplate.query("""
                SELECT id FROM school_class WHERE teacher_id = ? AND name = ?
                """, (row, index) -> row.getObject("id", UUID.class), teacherId, name);
        if (!existing.isEmpty()) {
            return existing.getFirst();
        }
        return jdbcTemplate.queryForObject("""
                INSERT INTO school_class(teacher_id, name, join_code)
                VALUES (?, ?, ?)
                RETURNING id
                """, UUID.class, teacherId, name, newJoinCode());
    }

    private void addMembers(UUID classId, List<UserEntity> students) {
        for (UserEntity student : students) {
            jdbcTemplate.update("""
                    INSERT INTO class_membership(class_id, student_id)
                    VALUES (?, ?)
                    ON CONFLICT (class_id, student_id) DO NOTHING
                    """, classId, student.getId());
        }
    }

    private BookSeed book(String slug) {
        List<BookSeed> books = jdbcTemplate.query("""
                SELECT edition.id AS edition_id, edition.book_id, edition.page_count
                FROM book_edition edition
                WHERE edition.source_url = ? AND edition.language_code = 'en'
                  AND edition.status = 'PUBLISHED'
                """, (row, index) -> new BookSeed(
                row.getObject("edition_id", UUID.class),
                row.getObject("book_id", UUID.class),
                row.getInt("page_count")
        ), "/content/original/" + slug);
        if (books.isEmpty()) {
            throw new IllegalStateException("Demo book edition was not found: " + slug);
        }
        return books.getFirst();
    }

    private void createAssignment(
            UUID classId,
            UUID teacherId,
            BookSeed edition,
            LocalDate dueDate,
            String note,
            List<UserEntity> targets
    ) {
        Integer existing = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM assignment WHERE class_id = ? AND note = ?
                """, Integer.class, classId, note);
        if (existing != null && existing > 0) {
            return;
        }
        UUID assignmentId = jdbcTemplate.queryForObject("""
                INSERT INTO assignment(class_id, teacher_id, edition_id, due_date, note)
                VALUES (?, ?, ?, ?, ?)
                RETURNING id
                """, UUID.class, classId, teacherId, edition.editionId(), dueDate, note);
        if (targets != null) {
            for (UserEntity student : targets) {
                jdbcTemplate.update("""
                        INSERT INTO assignment_student(assignment_id, student_id)
                        VALUES (?, ?)
                        ON CONFLICT (assignment_id, student_id) DO NOTHING
                        """, assignmentId, student.getId());
            }
        }
    }

    private void seedReadingHistory(LocalDate today, List<StudentProgress> progressSeeds) {
        Integer existingActivity = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM reading_activity activity
                JOIN app_user student ON student.id = activity.student_id
                WHERE student.email LIKE 'student__@readnest.test'
                """, Integer.class);
        if (existingActivity != null && existingActivity > 0) {
            return;
        }

        for (StudentProgress seed : progressSeeds) {
            int lastPage = "COMPLETED".equals(seed.status()) ? seed.edition().pageCount() : 0;
            jdbcTemplate.update("""
                    INSERT INTO reading_progress(
                        student_id, book_id, status, last_page, seconds_spent, completed_at, updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, CASE WHEN ? = 'COMPLETED' THEN CURRENT_TIMESTAMP ELSE NULL END,
                            CURRENT_TIMESTAMP)
                    ON CONFLICT (student_id, book_id) DO NOTHING
                    """, seed.student().getId(), seed.edition().bookId(), seed.status(),
                    lastPage, seed.secondsSpent(), seed.status());
        }

        List<UserEntity> seededStudents = progressSeeds.stream()
                    .map(StudentProgress::student)
                    .distinct()
                    .toList();
        for (int studentIndex = 0; studentIndex < seededStudents.size(); studentIndex++) {
            UserEntity student = seededStudents.get(studentIndex);
            StudentProgress primaryProgress = progressSeeds.stream()
                    .filter(progress -> progress.student().getId().equals(student.getId()))
                    .findFirst()
                    .orElseThrow();
            for (int sessionIndex = 0; sessionIndex < 3; sessionIndex++) {
                int daysAgo = Math.min(29, studentIndex * 3 + sessionIndex * 10);
                LocalDate activityDate = today.minusDays(daysAgo);
                var start = activityDate.atStartOfDay(ZoneOffset.UTC).toInstant().plusSeconds(60);
                int seconds = 80 + studentIndex * 11 + sessionIndex * 35;
                UUID sessionId = jdbcTemplate.queryForObject("""
                        INSERT INTO reading_session(
                            student_id, edition_id, started_at, ended_at, pages_read, last_heartbeat_at
                        )
                        VALUES (?, ?, ?, ?, ?, ?)
                        RETURNING id
                        """, UUID.class, student.getId(), primaryProgress.edition().editionId(),
                        Timestamp.from(start), Timestamp.from(start.plusSeconds(seconds)),
                        primaryProgress.status().equals("COMPLETED") ? 1 : 0,
                        Timestamp.from(start.plusSeconds(seconds)));
                jdbcTemplate.update("""
                        INSERT INTO reading_activity(session_id, student_id, book_id, activity_date, seconds_spent)
                        VALUES (?, ?, ?, ?, ?)
                        """, sessionId, student.getId(), primaryProgress.edition().bookId(), activityDate, seconds);
            }
        }
    }

    private String newJoinCode() {
        StringBuilder code = new StringBuilder(8);
        for (int index = 0; index < 8; index++) {
            code.append(JOIN_CODE_ALPHABET.charAt(RANDOM.nextInt(JOIN_CODE_ALPHABET.length())));
        }
        return code.toString();
    }

    private record BookSeed(UUID editionId, UUID bookId, int pageCount) {
    }

    private record StudentProgress(UserEntity student, BookSeed edition, String status, long secondsSpent) {
    }
}
