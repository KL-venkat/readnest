// Purpose: seed local demo accounts when a development-only password is configured.
package com.readnest.user.service;

import com.readnest.common.security.Role;
import com.readnest.user.entity.UserEntity;
import com.readnest.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
@ConditionalOnProperty(prefix = "readnest", name = "seed-demo-data", havingValue = "true")
@Order(0)
public class DemoUserInitializer implements ApplicationRunner {
    private static final Logger LOGGER = LoggerFactory.getLogger(DemoUserInitializer.class);
    private static final List<DemoUser> DEMO_USERS = List.of(
            new DemoUser("admin@readnest.test", "Readnest Admin", Role.ADMIN),
            new DemoUser("teacher@readnest.test", "Readnest Teacher", Role.TEACHER),
            new DemoUser("student@readnest.test", "Readnest Student", Role.STUDENT),
            new DemoUser("student01@readnest.test", "Asha Patel", Role.STUDENT),
            new DemoUser("student02@readnest.test", "Mateo Garcia", Role.STUDENT),
            new DemoUser("student03@readnest.test", "Leila Hassan", Role.STUDENT),
            new DemoUser("student04@readnest.test", "Arun Kumar", Role.STUDENT),
            new DemoUser("student05@readnest.test", "Sofia Martin", Role.STUDENT),
            new DemoUser("student06@readnest.test", "Noah Wilson", Role.STUDENT),
            new DemoUser("student07@readnest.test", "Priya Shah", Role.STUDENT),
            new DemoUser("student08@readnest.test", "Camila Lopez", Role.STUDENT),
            new DemoUser("student09@readnest.test", "Omar Ali", Role.STUDENT),
            new DemoUser("student10@readnest.test", "Mei Chen", Role.STUDENT)
    );

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String demoPassword;
    private final Environment environment;

    public DemoUserInitializer(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${readnest.demo-user-password:}") String demoPassword,
            Environment environment
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.demoPassword = demoPassword;
        this.environment = environment;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (demoPassword.isBlank()) {
            LOGGER.warn("Local demo accounts were not seeded; set READNEST_DEMO_USER_PASSWORD to enable them.");
            return;
        }
        int passwordBytes = demoPassword.getBytes(StandardCharsets.UTF_8).length;
        if (demoPassword.length() < 12 || passwordBytes > 72) {
            throw new IllegalStateException(
                    "READNEST_DEMO_USER_PASSWORD must be at least 12 characters and no more than 72 UTF-8 bytes."
            );
        }

        List<DemoUser> users = environment.acceptsProfiles(Profiles.of("dev"))
                ? DEMO_USERS
                : DEMO_USERS.stream().filter(demoUser -> demoUser.role() != Role.ADMIN).toList();
        for (DemoUser demoUser : users) {
            if (userRepository.existsByEmailIgnoreCase(demoUser.email())) {
                continue;
            }
            UserEntity user = new UserEntity();
            user.setEmail(demoUser.email());
            user.setDisplayName(demoUser.displayName());
            user.setRole(demoUser.role());
            user.setPasswordHash(passwordEncoder.encode(demoPassword));
            user.setPreferredLanguageCode("en");
            userRepository.save(user);
        }
        LOGGER.info("Local demo accounts are ready.");
    }

    private record DemoUser(String email, String displayName, Role role) {
    }
}
