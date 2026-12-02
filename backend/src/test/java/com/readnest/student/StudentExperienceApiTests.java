package com.readnest.student;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class StudentExperienceApiTests {
    @Container
    private static final PostgreSQLContainer<?> DATABASE =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("readnest_student_test")
                    .withUsername("readnest")
                    .withPassword("readnest");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
        registry.add("readnest.jwt.secret", () -> "test-only-signing-key-not-for-deployments-123456");
        registry.add("readnest.demo-user-password", () -> "student-test-demo-password");
    }

    @Test
    void exposesPersonalizedHomeAssignmentsFiltersPagesAndDictionary() throws Exception {
        String studentEmail = "student@readnest.test";
        mockMvc.perform(get("/api/student/home").with(user(studentEmail).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.readingLevel").value("Beginner"))
                .andExpect(jsonPath("$.streak.currentDays").value(0))
                .andExpect(jsonPath("$.recommendations", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$.continueReading", hasSize(0)));

        mockMvc.perform(get("/api/student/assignments").with(user(studentEmail).roles("STUDENT")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/books/filters")
                        .param("lang", "es")
                        .with(user(studentEmail).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.languages", hasSize(6)))
                .andExpect(jsonPath("$.genres[0].name").isNotEmpty());

        java.util.UUID bookId = jdbcTemplate.queryForObject(
                "SELECT book_id FROM book_edition WHERE source_url = '/content/original/lantern-hill' AND language_code = 'en'",
                java.util.UUID.class
        );
        java.util.UUID editionId = jdbcTemplate.queryForObject(
                "SELECT id FROM book_edition WHERE book_id = ? AND language_code = 'en'",
                java.util.UUID.class,
                bookId
        );
        mockMvc.perform(get("/api/books/{bookId}/editions", bookId)
                        .with(user(studentEmail).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));
        mockMvc.perform(get("/api/books/{bookId}/editions/{editionId}/pages/{page}", bookId, editionId, 1)
                        .with(user(studentEmail).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.textContent").isNotEmpty())
                .andExpect(jsonPath("$.direction").value("LTR"));
        mockMvc.perform(get("/api/dictionary/lookup")
                        .param("word", "seed")
                        .param("lang", "en")
                        .with(user(studentEmail).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.definition").isNotEmpty());
    }

    @Test
    void tracksReadingSessionsAndCompletesBooksAtTheLastPage() throws Exception {
        String studentEmail = "student@readnest.test";
        String editionId = jdbcTemplate.queryForObject(
                "SELECT id FROM book_edition WHERE source_url = '/content/original/seed-long-walk' AND language_code = 'en'",
                String.class
        );
        String startResponse = mockMvc.perform(post("/api/student/reading-sessions")
                        .with(user(studentEmail).roles("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"editionId\":\"" + editionId + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode session = objectMapper.readTree(startResponse);
        String sessionId = session.get("sessionId").asText();
        String bookId = session.get("bookId").asText();

        mockMvc.perform(put("/api/student/reading-sessions/{sessionId}/heartbeat", sessionId)
                        .with(user(studentEmail).roles("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPage\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.newlyEarnedBadgeCodes[0]").value("FIRST_BOOK"));
        mockMvc.perform(put("/api/student/reading-sessions/{sessionId}/heartbeat", sessionId)
                        .with(user(studentEmail).roles("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPage\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newlyEarnedBadgeCodes", hasSize(0)));
        mockMvc.perform(get("/api/student/progress/{bookId}", bookId)
                        .with(user(studentEmail).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastPage").value(1))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mockMvc.perform(get("/api/student/badges")
                        .header("Accept-Language", "fr-CA,fr;q=0.9")
                        .with(user(studentEmail).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.badges[0].name").value("Premier livre"));

        mockMvc.perform(post("/api/student/reading-sessions/{sessionId}/end", sessionId)
                        .with(user(studentEmail).roles("STUDENT")))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/student/reading-sessions/{sessionId}/end", sessionId)
                        .with(user(studentEmail).roles("STUDENT")))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/student/home").with(user(studentEmail).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.streak.currentDays").value(0));
    }

    @Test
    void localizesQuizQuestionsFallsBackToEnglishAndGradesAfterSubmission() throws Exception {
        String studentEmail = "student@readnest.test";
        UUID bookId = jdbcTemplate.queryForObject("""
                SELECT book_id FROM book_edition
                WHERE source_url = '/content/original/seed-long-walk' AND language_code = 'en'
                """, UUID.class);
        UUID quizId = jdbcTemplate.queryForObject(
                "SELECT id FROM quiz WHERE book_id = ?", UUID.class, bookId
        );

        mockMvc.perform(get("/api/student/quizzes")
                        .header("Accept-Language", "es")
                        .with(user(studentEmail).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].bookTitle").isNotEmpty());

        mockMvc.perform(get("/api/student/quizzes/books/{bookId}", bookId)
                        .header("Accept-Language", "hi-IN,hi;q=0.9")
                        .with(user(studentEmail).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.languageUsed").value("en"))
                .andExpect(jsonPath("$.fellBackToEnglish").value(true));

        String startedResponse = mockMvc.perform(post("/api/student/quizzes/{quizId}/attempts", quizId)
                        .header("Accept-Language", "hi-IN,hi;q=0.9")
                        .with(user(studentEmail).roles("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.languageUsed").value("en"))
                .andExpect(jsonPath("$.completed").value(false))
                .andExpect(jsonPath("$.questions[0].correctOptionIndex").doesNotExist())
                .andExpect(jsonPath("$.results", hasSize(0)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode started = objectMapper.readTree(startedResponse);
        String attemptId = started.get("attemptId").asText();
        ArrayNode answers = objectMapper.createArrayNode();
        for (JsonNode question : started.get("questions")) {
            String questionId = question.get("questionId").asText();
            int correctIndex = jdbcTemplate.queryForObject("""
                    SELECT correct_option_index FROM quiz_attempt_question
                    WHERE attempt_id = ? AND question_id = ?
                    """, Integer.class, UUID.fromString(attemptId), UUID.fromString(questionId));
            ObjectNode answer = objectMapper.createObjectNode();
            answer.put("questionId", questionId);
            answer.put("selectedOptionIndex", correctIndex);
            answers.add(answer);
        }

        mockMvc.perform(post("/api/student/quiz-attempts/{attemptId}/submit", attemptId)
                        .with(user(studentEmail).roles("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("answers", answers))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true))
                .andExpect(jsonPath("$.score").value(100.0))
                .andExpect(jsonPath("$.results[0].correct").value(true))
                .andExpect(jsonPath("$.results[0].explanation").isNotEmpty());
    }

    @Test
    void preventsStudentsFromCallingTeacherQuizEndpoints() throws Exception {
        mockMvc.perform(get("/api/teacher/classes/{classId}/quiz-results", java.util.UUID.randomUUID())
                        .with(user("student@readnest.test").roles("STUDENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void restrictsStudentExperienceEndpointsToStudents() throws Exception {
        mockMvc.perform(get("/api/student/home").with(user("teacher").roles("TEACHER")))
                .andExpect(status().isForbidden());
    }
}
