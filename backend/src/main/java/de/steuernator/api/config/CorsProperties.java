package de.steuernator.api.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Erlaubte Origins für CORS auf {@code /api/**} (Standard: Frontend-Dev-Server). */
@ConfigurationProperties(prefix = "steuernator.cors")
public record CorsProperties(@DefaultValue("http://localhost:3000") List<String> allowedOrigins) {
}
