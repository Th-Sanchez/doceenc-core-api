package dev.peluci.doceenccoreapi.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Arrays;
import java.util.List;

@ConfigurationProperties(prefix = "app.cors")
public record CorsProperties(String allowedOrigin) {

    public List<String> allowedOrigins() {
        if (allowedOrigin == null || allowedOrigin.isBlank()) {
            return List.of();
        }
        return Arrays.stream(allowedOrigin.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();
    }
}
