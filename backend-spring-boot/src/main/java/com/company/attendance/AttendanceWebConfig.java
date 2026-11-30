package com.company.attendance;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;

@Configuration
public class AttendanceWebConfig implements WebMvcConfigurer {

    private final String[] allowedOrigins;

    public AttendanceWebConfig(@Value("${app.cors.allowed-origins:}") String configuredOrigins) {
        allowedOrigins = Arrays.stream(configuredOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toArray(String[]::new);
        if (Arrays.asList(allowedOrigins).contains("*")) {
            throw new IllegalArgumentException("Attendance CORS requires explicit origins");
        }
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (allowedOrigins.length > 0) {
            registry.addMapping("/api/v1/attendance/**")
                    .allowedOrigins(allowedOrigins)
                    .allowedMethods("GET")
                    .allowCredentials(true);
        }
    }
}
