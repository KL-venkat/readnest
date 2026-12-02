// Purpose: start the Readnest Spring Boot application.
package com.readnest;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;

@SpringBootApplication
@OpenAPIDefinition(info = @Info(
        title = "Readnest API",
        version = "v1",
        description = "API for the Readnest classroom digital reading platform."
))
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT"
)
public class ReadnestApplication {
    public static void main(String[] args) {
        SpringApplication.run(ReadnestApplication.class, args);
    }
}
