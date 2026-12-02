// Purpose: verify registration and login against a disposable PostgreSQL database.
package com.readnest;

import com.readnest.auth.dto.AuthResponse;
import com.readnest.auth.dto.LoginRequest;
import com.readnest.auth.dto.RefreshRequest;
import com.readnest.auth.dto.RegisterRequest;
import com.readnest.auth.dto.UserProfileResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class ReadnestApplicationTests {
    @Container
    private static final PostgreSQLContainer<?> DATABASE =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("readnest_test")
                    .withUsername("readnest")
                    .withPassword("readnest");

    @Autowired
    private ObjectMapper objectMapper;

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
        registry.add("readnest.jwt.secret", () -> "test-only-signing-key-not-for-deployments-123456");
    }

    @Test
    void registersAndAuthenticatesStudentAccounts() throws Exception {
        String email = "student-" + UUID.randomUUID() + "@readnest.test";
        RegisterRequest registration = new RegisterRequest(
                "Sample Reader",
                email,
                "A-Long-Password-123!",
                "hi"
        );

        HttpResponse<String> registrationResponse = sendJson("/api/auth/register", registration, null);
        assertThat(registrationResponse.statusCode()).isEqualTo(201);
        AuthResponse registered = objectMapper.readValue(registrationResponse.body(), AuthResponse.class);
        assertThat(registered.user().role().name()).isEqualTo("STUDENT");

        HttpResponse<String> loginResponse = sendJson(
                "/api/auth/login",
                new LoginRequest(email, registration.password()),
                null
        );
        assertThat(loginResponse.statusCode()).isEqualTo(200);
        AuthResponse loggedIn = objectMapper.readValue(loginResponse.body(), AuthResponse.class);
        assertThat(loggedIn.accessToken()).isNotBlank();

        HttpResponse<String> profileResponse = sendGet("/api/auth/me", loggedIn.accessToken(), "hi");
        assertThat(profileResponse.statusCode()).isEqualTo(200);
        UserProfileResponse profile = objectMapper.readValue(profileResponse.body(), UserProfileResponse.class);
        assertThat(profile.preferredLanguageCode()).isEqualTo("hi");

        HttpResponse<String> preferenceResponse = sendPut(
                "/api/auth/preferred-language",
                java.util.Map.of("preferredLanguageCode", "es"),
                loggedIn.accessToken()
        );
        assertThat(preferenceResponse.statusCode()).isEqualTo(200);
        UserProfileResponse updatedProfile = objectMapper.readValue(preferenceResponse.body(), UserProfileResponse.class);
        assertThat(updatedProfile.preferredLanguageCode()).isEqualTo("es");

        HttpResponse<String> restrictedResponse = sendGet(
                "/api/admin/users",
                loggedIn.accessToken(),
                "fr"
        );
        assertThat(restrictedResponse.statusCode()).isEqualTo(403);
        assertThat(restrictedResponse.body()).contains("FORBIDDEN", "autorisé");

        HttpResponse<String> preferredLanguageResponse = sendGet(
                "/api/admin/users",
                loggedIn.accessToken(),
                null
        );
        assertThat(preferredLanguageResponse.statusCode()).isEqualTo(403);
        assertThat(preferredLanguageResponse.body()).contains("No tienes permiso");

        HttpResponse<String> refreshResponse = sendJson(
                "/api/auth/refresh",
                new RefreshRequest(loggedIn.refreshToken()),
                null
        );
        assertThat(refreshResponse.statusCode()).isEqualTo(200);
        AuthResponse refreshed = objectMapper.readValue(refreshResponse.body(), AuthResponse.class);
        assertThat(refreshed.refreshToken()).isNotEqualTo(loggedIn.refreshToken());

        HttpResponse<String> replayResponse = sendJson(
                "/api/auth/refresh",
                new RefreshRequest(loggedIn.refreshToken()),
                null
        );
        assertThat(replayResponse.statusCode()).isEqualTo(401);
        assertThat(replayResponse.body()).contains("INVALID_REFRESH_TOKEN");
    }

    private HttpResponse<String> sendJson(String path, Object body, String accessToken)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Accept-Language", "en")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)));
        if (accessToken != null) {
            request.header("Authorization", "Bearer " + accessToken);
        }
        return httpClient.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> sendGet(String path, String accessToken, String language)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + accessToken);
        if (language != null) {
            request.header("Accept-Language", language);
        }
        return httpClient.send(request.GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> sendPut(String path, Object body, String accessToken)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Accept-Language", "en")
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + accessToken)
                .PUT(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
