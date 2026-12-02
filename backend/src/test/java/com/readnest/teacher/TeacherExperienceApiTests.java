package com.readnest.teacher;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.readnest.common.security.Role;
import com.readnest.user.entity.UserEntity;
import com.readnest.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class TeacherExperienceApiTests {
    @Container
    private static final PostgreSQLContainer<?> DATABASE =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("readnest_teacher_test")
                    .withUsername("readnest")
                    .withPassword("readnest");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
        registry.add("readnest.jwt.secret", () -> "test-only-signing-key-not-for-deployments-123456");
        registry.add("readnest.demo-user-password", () -> "teacher-api-test-password");
    }

    @Test
    void managesClassesJoinCodesStudentsAndTargetedAssignments() throws Exception {
        MvcResult createdClass = mockMvc.perform(post("/api/teacher/classes")
                        .with(user("teacher@readnest.test").roles("TEACHER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"API class"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("API class"))
                .andReturn();
        JsonNode classroom = objectMapper.readTree(createdClass.getResponse().getContentAsString());
        String classId = classroom.get("id").asText();
        String originalCode = classroom.get("joinCode").asText();
        UserEntity firstStudent = findUser("student01@readnest.test");

        mockMvc.perform(post("/api/teacher/classes/{classId}/students", classId)
                        .with(user("teacher@readnest.test").roles("TEACHER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"student01@readnest.test"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.studentId").value(firstStudent.getId().toString()));

        MvcResult regenerated = mockMvc.perform(post(
                                "/api/teacher/classes/{classId}/join-code/regenerate", classId)
                        .with(user("teacher@readnest.test").roles("TEACHER")))
                .andExpect(status().isOk())
                .andReturn();
        String joinCode = objectMapper.readTree(regenerated.getResponse().getContentAsString())
                .get("joinCode").asText();
        assertThat(joinCode).isNotEqualTo(originalCode);

        mockMvc.perform(post("/api/student/classes/join")
                        .with(user("student02@readnest.test").roles("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("joinCode", joinCode))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.classId").value(classId))
                .andExpect(jsonPath("$.teacherName").value("Readnest Teacher"));
        mockMvc.perform(post("/api/student/classes/join")
                        .with(user("student02@readnest.test").roles("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("joinCode", joinCode))))
                .andExpect(status().isConflict());

        UUID editionId = edition("moon-bell");
        MvcResult createdAssignment = mockMvc.perform(post(
                                "/api/teacher/classes/{classId}/assignments", classId)
                        .with(user("teacher@readnest.test").roles("TEACHER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"editionId":"%s","dueDate":"%s","note":"Read together","studentIds":["%s"],"maxQuizAttempts":1}
                                """.formatted(editionId, LocalDate.now().plusDays(2), firstStudent.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.note").value("Read together"))
                .andExpect(jsonPath("$.maxQuizAttempts").value(1))
                .andExpect(jsonPath("$.totalStudents").value(1))
                .andReturn();
        String assignmentId = objectMapper.readTree(createdAssignment.getResponse().getContentAsString())
                .get("assignmentId").asText();
        UUID quizId = jdbcTemplate.queryForObject("""
                SELECT DISTINCT quiz.id
                FROM quiz
                JOIN book_edition edition ON edition.book_id = quiz.book_id
                WHERE edition.id = ?
                """, UUID.class, editionId);
        mockMvc.perform(post("/api/student/quizzes/{quizId}/attempts", quizId)
                        .with(user(firstStudent.getEmail()).roles("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"assignmentId":"%s"}
                                """.formatted(assignmentId)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/student/quizzes/{quizId}/attempts", quizId)
                        .with(user(firstStudent.getEmail()).roles("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"assignmentId":"%s"}
                                """.formatted(assignmentId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("QUIZ_ATTEMPTS_EXHAUSTED"));

        JsonNode secondStudentAssignments = objectMapper.readTree(mockMvc.perform(
                        get("/api/student/assignments")
                                .with(user("student02@readnest.test").roles("STUDENT")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(containsAssignment(secondStudentAssignments, assignmentId)).isFalse();

        mockMvc.perform(put("/api/teacher/classes/{classId}/assignments/{assignmentId}", classId, assignmentId)
                        .with(user("teacher@readnest.test").roles("TEACHER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"editionId":"%s","dueDate":null,"note":"Updated","studentIds":null}
                                """.formatted(editionId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStudents").value(2));
        mockMvc.perform(delete("/api/teacher/classes/{classId}/assignments/{assignmentId}", classId, assignmentId)
                        .with(user("teacher@readnest.test").roles("TEACHER")))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/teacher/classes/{classId}/students/{studentId}", classId, firstStudent.getId())
                        .with(user("teacher@readnest.test").roles("TEACHER")))
                .andExpect(status().isNoContent());
        mockMvc.perform(put("/api/teacher/classes/{classId}", classId)
                        .with(user("teacher@readnest.test").roles("TEACHER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Renamed class"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed class"));
        mockMvc.perform(post("/api/teacher/classes/{classId}/archive", classId)
                        .with(user("teacher@readnest.test").roles("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archivedAt").isNotEmpty());
        mockMvc.perform(put("/api/teacher/classes/{classId}", classId)
                        .with(user("teacher@readnest.test").roles("TEACHER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Should fail"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void seedsTwoDemoClassesWithSixStudentsAndAssignmentsEach() throws Exception {
        JsonNode classes = objectMapper.readTree(mockMvc.perform(get("/api/teacher/classes")
                        .with(user("teacher@readnest.test").roles("TEACHER")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        JsonNode maple = findClass(classes, "Maple Readers");
        JsonNode river = findClass(classes, "River Readers");

        assertThat(maple.get("studentCount").asInt()).isEqualTo(6);
        assertThat(maple.get("assignmentCount").asInt()).isEqualTo(2);
        assertThat(river.get("studentCount").asInt()).isEqualTo(6);
        assertThat(river.get("assignmentCount").asInt()).isEqualTo(2);
        Integer uniqueStudents = jdbcTemplate.queryForObject("""
                SELECT COUNT(DISTINCT membership.student_id)
                FROM class_membership membership
                JOIN school_class classroom ON classroom.id = membership.class_id
                WHERE classroom.teacher_id = ?
                  AND classroom.name IN ('Maple Readers', 'River Readers')
                """, Integer.class, findUser("teacher@readnest.test").getId());
        assertThat(uniqueStudents).isEqualTo(10);
    }

    @Test
    void deniesStudentsAndTeachersWhoDoNotOwnAClass() throws Exception {
        UserEntity owner = findUser("teacher@readnest.test");
        UserEntity otherTeacher = createUser("teacher-outsider-" + UUID.randomUUID() + "@readnest.test", Role.TEACHER);
        UUID classId = jdbcTemplate.queryForObject("""
                INSERT INTO school_class(teacher_id, name, join_code)
                VALUES (?, ?, ?)
                RETURNING id
                """, UUID.class, owner.getId(), "Private class", uniqueCode());

        mockMvc.perform(get("/api/teacher/classes")
                        .with(user("student@readnest.test").roles("STUDENT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/teacher/classes/{classId}", classId)
                        .with(user(otherTeacher.getEmail()).roles("TEACHER")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CLASS_NOT_FOUND"));
    }

    @Test
    void calculatesReportsAndExportsOnlyOwnedClassProgress() throws Exception {
        UserEntity teacher = createUser("report-teacher-" + UUID.randomUUID() + "@readnest.test", Role.TEACHER);
        UserEntity completedStudent = createUser("report-complete-" + UUID.randomUUID() + "@readnest.test", Role.STUDENT);
        UserEntity overdueStudent = createUser("report-overdue-" + UUID.randomUUID() + "@readnest.test", Role.STUDENT);
        UUID classId = jdbcTemplate.queryForObject("""
                INSERT INTO school_class(teacher_id, name, join_code)
                VALUES (?, 'Report class', ?)
                RETURNING id
                """, UUID.class, teacher.getId(), uniqueCode());
        jdbcTemplate.update(
                "INSERT INTO class_membership(class_id, student_id) VALUES (?, ?), (?, ?)",
                classId, completedStudent.getId(), classId, overdueStudent.getId()
        );
        UUID editionId = edition("seed-long-walk");
        UUID bookId = jdbcTemplate.queryForObject(
                "SELECT book_id FROM book_edition WHERE id = ?", UUID.class, editionId
        );
        UUID assignmentId = jdbcTemplate.queryForObject("""
                INSERT INTO assignment(class_id, teacher_id, edition_id, due_date, note)
                VALUES (?, ?, ?, CURRENT_DATE - 1, 'Report assignment')
                RETURNING id
                """, UUID.class, classId, teacher.getId(), editionId);
        int pageCount = jdbcTemplate.queryForObject(
                "SELECT page_count FROM book_edition WHERE id = ?", Integer.class, editionId
        );
        jdbcTemplate.update("""
                INSERT INTO reading_progress(
                    student_id, book_id, status, last_page, seconds_spent, completed_at, updated_at
                )
                VALUES (?, ?, 'COMPLETED', ?, 125, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, completedStudent.getId(), bookId, pageCount);
        UUID sessionId = jdbcTemplate.queryForObject("""
                INSERT INTO reading_session(student_id, edition_id, ended_at, pages_read)
                VALUES (?, ?, CURRENT_TIMESTAMP, ?)
                RETURNING id
                """, UUID.class, completedStudent.getId(), editionId, pageCount);
        jdbcTemplate.update("""
                INSERT INTO reading_activity(session_id, student_id, book_id, activity_date, seconds_spent)
                VALUES (?, ?, ?, CURRENT_DATE, 95)
                """, sessionId, completedStudent.getId(), bookId);

        mockMvc.perform(get("/api/teacher/classes/{classId}/reports/completion", classId)
                        .with(user(teacher.getEmail()).roles("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].assignmentId").value(assignmentId.toString()))
                .andExpect(jsonPath("$[0].completedStudents").value(1))
                .andExpect(jsonPath("$[0].totalStudents").value(2))
                .andExpect(jsonPath("$[0].completionRate").value(50.0));

        mockMvc.perform(get("/api/teacher/classes/{classId}/reports/reading-time", classId)
                        .param("days", "7")
                        .with(user(teacher.getEmail()).roles("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days").value(7))
                .andExpect(jsonPath("$.dailyTotals[6].seconds").value(95))
                .andExpect(jsonPath("$.studentDailyTotals[0].seconds").value(95));
        mockMvc.perform(get("/api/teacher/classes/{classId}/reports/reading-time", classId)
                        .param("days", "14")
                        .with(user(teacher.getEmail()).roles("TEACHER")))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/teacher/classes/{classId}/reports/reading-levels", classId)
                        .with(user(teacher.getEmail()).roles("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].readingLevel").value("Beginner"))
                .andExpect(jsonPath("$[0].studentCount").value(1))
                .andExpect(jsonPath("$[1].readingLevel").value("Unassessed"))
                .andExpect(jsonPath("$[1].studentCount").value(1));

        mockMvc.perform(get("/api/teacher/classes/{classId}/reports/alerts", classId)
                        .with(user(teacher.getEmail()).roles("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].studentId").value(overdueStudent.getId().toString()))
                .andExpect(jsonPath("$[0].overdueAssignmentCount").value(1));

        mockMvc.perform(get("/api/teacher/dashboard")
                        .with(user(teacher.getEmail()).roles("TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.classCount").value(1))
                .andExpect(jsonPath("$.studentCount").value(2))
                .andExpect(jsonPath("$.activeReadersThisWeek").value(1))
                .andExpect(jsonPath("$.overdueAssignments").value(1))
                .andExpect(jsonPath("$.completionByAssignment[0].completionRate").value(50.0));

        MvcResult csv = mockMvc.perform(get(
                                "/api/teacher/classes/{classId}/reports/progress.csv", classId)
                        .with(user(teacher.getEmail()).roles("TEACHER")))
                .andExpect(status().isOk())
                .andReturn();
        String csvBody = csv.getResponse().getContentAsString();
        assertThat(csvBody).contains(completedStudent.getEmail(), overdueStudent.getEmail(), "OVERDUE");

        mockMvc.perform(get("/api/teacher/classes/{classId}/reports/completion", classId)
                        .with(user("teacher@readnest.test").roles("TEACHER")))
                .andExpect(status().isNotFound());
    }

    private UserEntity findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email).orElseThrow();
    }

    private UserEntity createUser(String email, Role role) {
        UserEntity user = new UserEntity();
        user.setEmail(email);
        user.setDisplayName(email.substring(0, email.indexOf('@')));
        user.setRole(role);
        user.setPasswordHash(passwordEncoder.encode("teacher-test-password"));
        return userRepository.saveAndFlush(user);
    }

    private UUID edition(String slug) {
        return jdbcTemplate.queryForObject("""
                SELECT id FROM book_edition
                WHERE source_url = ? AND language_code = 'en'
                """, UUID.class, "/content/original/" + slug);
    }

    private String uniqueCode() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }

    private boolean containsAssignment(JsonNode assignments, String assignmentId) {
        for (JsonNode assignment : assignments) {
            if (assignment.get("assignmentId").asText().equals(assignmentId)) {
                return true;
            }
        }
        return false;
    }

    private JsonNode findClass(JsonNode classes, String name) {
        for (JsonNode classroom : classes) {
            if (classroom.get("name").asText().equals(name)) {
                return classroom;
            }
        }
        throw new AssertionError("Demo class was not seeded: " + name);
    }
}
