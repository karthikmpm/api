package com.company.attendance;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
public class AttendanceSecurityConfig {

    private static final String ATTENDANCE_ENDPOINTS = "/api/v1/attendance/**";

    @Bean
    @Profile("!local-test & !demo")
    SecurityFilterChain productionSecurity(HttpSecurity http,
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuer,
            @Value("${spring.security.oauth2.resourceserver.jwt.audiences}") String audience,
            @Value("${DB_ENCRYPT:true}") boolean databaseEncrypt,
            @Value("${DB_TRUST_SERVER_CERTIFICATE:false}") boolean trustServerCertificate) throws Exception {
        if (!issuer.startsWith("https://") || audience.isBlank()) {
            throw new IllegalArgumentException("Configure an HTTPS JWT issuer and an attendance token audience");
        }
        if (!databaseEncrypt || trustServerCertificate) {
            throw new IllegalArgumentException("Verify the attendance database TLS certificate and hostname");
        }
        return configure(http)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/liveness", "/actuator/health/readiness").permitAll()
                        .requestMatchers(ATTENDANCE_ENDPOINTS).hasAuthority("SCOPE_attendance.read")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean
    @Profile("local-test")
    SecurityFilterChain localTestSecurity(HttpSecurity http,
            @Value("${server.address}") String address,
            @Value("${DB_HOST}") String databaseHost) throws Exception {
        if (!"127.0.0.1".equals(address) || !"127.0.0.1".equals(databaseHost)) {
            throw new IllegalArgumentException("The local-test profile requires loopback API and database addresses");
        }
        return configure(http)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/liveness", "/actuator/health/readiness", ATTENDANCE_ENDPOINTS)
                        .permitAll()
                        .anyRequest().denyAll())
                .build();
    }

            @Bean
            @Profile("demo")
            SecurityFilterChain demoSecurity(HttpSecurity http,
                @Value("${server.address}") String address) throws Exception {
            if (!"127.0.0.1".equals(address)) {
                throw new IllegalArgumentException("The demo profile must bind to 127.0.0.1 only");
            }
            return configure(http)
                .authorizeHttpRequests(auth -> auth
                    .requestMatchers("/actuator/health/liveness", "/actuator/health/readiness",
                        ATTENDANCE_ENDPOINTS)
                    .permitAll()
                    .anyRequest().denyAll())
                .build();
            }

    private HttpSecurity configure(HttpSecurity http) {
        return http.cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
    }
}
