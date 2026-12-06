package de.steuernator.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Einstiegspunkt der REST-API (Swagger UI: /swagger-ui.html, Healthcheck: /actuator/health). */
@SpringBootApplication
@ConfigurationPropertiesScan
public class SteuernatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(SteuernatorApplication.class, args);
    }
}
