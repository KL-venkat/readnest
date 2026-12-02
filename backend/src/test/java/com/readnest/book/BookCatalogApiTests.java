// Purpose: verify multilingual catalog fallback, search, and administrator CRUD.
package com.readnest.book;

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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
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
class BookCatalogApiTests {
    @Container
    private static final PostgreSQLContainer<?> DATABASE =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("readnest_catalog_test")
                    .withUsername("readnest")
                    .withPassword("readnest");

    @Autowired
    private MockMvc mockMvc;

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
        registry.add("readnest.demo-user-password", () -> "catalog-test-demo-password");
    }

    @Test
    void seedsLocalDemoAccountsWithRolesAndHashedPasswords() {
        Map<String, Role> demoRoles = Map.of(
                "admin@readnest.test", Role.ADMIN,
                "teacher@readnest.test", Role.TEACHER,
                "student@readnest.test", Role.STUDENT
        );
        for (Map.Entry<String, Role> expected : demoRoles.entrySet()) {
            UserEntity user = userRepository.findByEmailIgnoreCase(expected.getKey()).orElseThrow();
            assertThat(user.getRole()).isEqualTo(expected.getValue());
            assertThat(user.getPasswordHash()).isNotEqualTo("catalog-test-demo-password");
            assertThat(passwordEncoder.matches("catalog-test-demo-password", user.getPasswordHash())).isTrue();
        }
    }

    @Test
    void selectsBestAvailableEditionAndSearchesWithinEachEditionLanguage() throws Exception {
        mockMvc.perform(get("/api/books"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/books")
                        .param("lang", "hi")
                        .param("size", "100")
                        .with(user("reader").roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(8))
                .andExpect(jsonPath("$.content[0].languageCode").value("en"))
                .andExpect(jsonPath("$.content[0].availableLanguages", hasSize(3)))
                .andExpect(jsonPath("$.content[0].license").value("CC0-1.0"));

        mockMvc.perform(get("/api/books")
                        .param("lang", "es")
                        .param("q", "primavera")
                        .with(user("reader").roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].languageCode").value("es"))
                .andExpect(jsonPath("$.content[0].title").value("El largo viaje de la semilla"));

        mockMvc.perform(get("/api/books")
                        .param("lang", "xx")
                        .header("Accept-Language", "hi")
                        .with(user("reader").roles("STUDENT")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("LANGUAGE_NOT_SUPPORTED"))
                .andExpect(jsonPath("$.message").value("अनुरोधित सामग्री भाषा सक्षम नहीं है।"));
    }

    @Test
    void administratorsCanCreateUpdateAndDeleteWorksAndEditions() throws Exception {
        String admin = "catalog-admin";
        String bookResponse = mockMvc.perform(post("/api/admin/books")
                        .with(user(admin).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"genreCodes":["nature"]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.genreCodes[0]").value("nature"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode book = objectMapper.readTree(bookResponse);
        String bookId = book.get("id").asText();

        mockMvc.perform(put("/api/admin/books/{bookId}", bookId)
                        .with(user(admin).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"genreCodes":["adventure"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.genreCodes[0]").value("adventure"));

        mockMvc.perform(get("/api/admin/books/{bookId}", bookId)
                        .with(user("teacher").roles("TEACHER")))
                .andExpect(status().isForbidden());

        String editionResponse = mockMvc.perform(post("/api/admin/books/{bookId}/editions", bookId)
                        .with(user(admin).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editionJson("en", "First title", "DRAFT")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String editionId = objectMapper.readTree(editionResponse).get("id").asText();

        mockMvc.perform(put("/api/admin/books/{bookId}/editions/{editionId}", bookId, editionId)
                        .with(user(admin).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editionJson("en", "Published title", "PUBLISHED")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Published title"));

        mockMvc.perform(get("/api/books")
                        .param("lang", "en")
                        .param("q", "Published title")
                        .with(user("reader").roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Published title"));

        mockMvc.perform(get("/api/books/{bookId}", bookId)
                        .param("lang", "en")
                        .with(user("reader").roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Published title"));

        mockMvc.perform(delete("/api/admin/books/{bookId}/editions/{editionId}", bookId, editionId)
                        .with(user(admin).roles("ADMIN")))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/admin/books/{bookId}", bookId)
                        .with(user(admin).roles("ADMIN")))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/admin/books/{bookId}", bookId)
                        .with(user(admin).roles("ADMIN")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BOOK_NOT_FOUND"));

        mockMvc.perform(get("/api/books/{bookId}", "not-a-uuid")
                        .with(user("reader").roles("STUDENT")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void pageImportPreviewValidatesAndAtomicImportPreservesExistingPages() throws Exception {
        String admin = "admin@readnest.test";
        String bookResponse = mockMvc.perform(post("/api/admin/books")
                        .with(user(admin).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"genreCodes":[]}
                                """))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String bookId = objectMapper.readTree(bookResponse).get("id").asText();
        String editionResponse = mockMvc.perform(post("/api/admin/books/{bookId}/editions", bookId)
                        .with(user(admin).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editionJson("en", "Import test", "DRAFT")))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String editionId = objectMapper.readTree(editionResponse).get("id").asText();
        String pagesEndpoint = "/api/admin/books/{bookId}/editions/{editionId}/pages";

        mockMvc.perform(get("/api/admin/books")
                        .param("status", "DRAFT")
                        .param("language", "en")
                        .with(user(admin).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..title", hasItem("Import test")));

        mockMvc.perform(post(pagesEndpoint + "/import", bookId, editionId)
                        .with(user(admin).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"format":"JSON","content":"[{\\"pageNumber\\":1,\\"textContent\\":\\"Existing page\\"}]","allOrNothing":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedCount").value(1));

        mockMvc.perform(post(pagesEndpoint + "/import/preview", bookId, editionId)
                        .with(user("student").roles("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"format":"JSON","content":"[]","allOrNothing":true}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post(pagesEndpoint + "/import/preview", bookId, editionId)
                        .with(user(admin).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"format":"JSON","content":"[{\\"pageNumber\\":1,\\"textContent\\":\\"Replacement\\"},{\\"pageNumber\\":0,\\"textContent\\":\\"Invalid\\"}]","allOrNothing":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validCount").value(1))
                .andExpect(jsonPath("$.importedCount").value(0))
                .andExpect(jsonPath("$.replacedExistingPages").value(false))
                .andExpect(jsonPath("$.errors", hasSize(1)));

        mockMvc.perform(post(pagesEndpoint + "/import/preview", bookId, editionId)
                        .with(user(admin).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"format":"CSV","content":"pageNumber,textContent,imageUrl,audioUrl\\n1,\\"A, quoted story\\",,\\n2,,,","allOrNothing":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validCount").value(1))
                .andExpect(jsonPath("$.errors[0].code").value("page_content_required"));

        mockMvc.perform(post(pagesEndpoint + "/import", bookId, editionId)
                        .with(user(admin).roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"format":"JSON","content":"[{\\"pageNumber\\":1,\\"textContent\\":\\"Replacement\\"},{\\"pageNumber\\":0,\\"textContent\\":\\"Invalid\\"}]","allOrNothing":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedCount").value(0))
                .andExpect(jsonPath("$.replacedExistingPages").value(false));

        mockMvc.perform(get(pagesEndpoint, bookId, editionId)
                        .with(user(admin).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].textContent").value("Existing page"));
    }

    @Test
    void adminLanguageAndAuditEndpointsRejectNonAdminsAndSelfDemotion() throws Exception {
        mockMvc.perform(get("/api/admin/languages")
                        .with(user("student").roles("STUDENT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/audit-log")
                        .with(user("teacher").roles("TEACHER")))
                .andExpect(status().isForbidden());

        String adminId = userRepository.findByEmailIgnoreCase("admin@readnest.test")
                .orElseThrow()
                .getId()
                .toString();
        mockMvc.perform(put("/api/admin/users/{userId}/role", adminId)
                        .with(user("admin@readnest.test").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role":"TEACHER"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ADMIN_SELF_DEMOTION"));
        mockMvc.perform(put("/api/admin/users/{userId}/status", adminId)
                        .with(user("admin@readnest.test").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"enabled":false}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ADMIN_SELF_DEACTIVATION"));
    }

    private String editionJson(String language, String title, String editionStatus) {
        return """
                {
                  "languageCode": "%s",
                  "title": "%s",
                  "description": "Original test story.",
                  "readingLevel": "Beginner",
                  "pageCount": 1,
                  "license": "CC0-1.0",
                  "sourceUrl": "/content/test/original",
                  "status": "%s"
                }
                """.formatted(language, title, editionStatus);
    }
}
