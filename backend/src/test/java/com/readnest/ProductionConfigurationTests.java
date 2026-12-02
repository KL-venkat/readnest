package com.readnest;

import com.readnest.book.service.CoverImageStorageService;
import com.readnest.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@Testcontainers(disabledWithoutDocker = true)
class ProductionConfigurationTests {
    @Container
    private static final PostgreSQLContainer<?> DATABASE =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("readnest_production_config_test")
                    .withUsername("readnest")
                    .withPassword("readnest");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private Environment environment;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("DATABASE_URL", () -> "jdbc:postgresql://"
                + DATABASE.getHost() + ":" + DATABASE.getFirstMappedPort() + "/"
                + DATABASE.getDatabaseName() + "?user=" + DATABASE.getUsername()
                + "&password=" + DATABASE.getPassword() + "&sslmode=disable");
        registry.add("JWT_SECRET", () -> "production-profile-test-signing-key-123456789");
        registry.add("CORS_ALLOWED_ORIGINS", () -> "https://readnest.example.test");
        registry.add("SEED_DEMO_DATA", () -> "false");
        registry.add("spring.datasource.hikari.data-source-properties.sslmode", () -> "disable");
    }

    @Test
    void productionProfileExposesOnlyHealthAndDoesNotSeedOrRegisterLocalStorage() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());

        mockMvc.perform(get("/actuator/env"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isNotFound());

        assertThat(environment.getProperty("management.endpoints.web.exposure.include"))
                .isEqualTo("health");
        assertThat(userRepository.count()).isZero();
        assertThat(applicationContext.getBeansOfType(CoverImageStorageService.class)).isEmpty();
    }
}
