package com.company.attendance;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

@Configuration
public class AttendanceWebConfig implements WebMvcConfigurer {

    private static final HandlerInterceptor NO_CACHE_INTERCEPTOR = new HandlerInterceptor() {
        @Override
        public boolean preHandle(jakarta.servlet.http.HttpServletRequest request,
                jakarta.servlet.http.HttpServletResponse response, Object handler) {
            response.setHeader("Cache-Control", "no-store, max-age=0");
            response.setHeader("Pragma", "no-cache");
            return true;
        }
    };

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
                    .allowedHeaders("Authorization", "Content-Type", "Accept")
                    .allowCredentials(false)
                    .maxAge(3600);
        }
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(NO_CACHE_INTERCEPTOR).addPathPatterns("/api/v1/attendance/**");
    }
}
