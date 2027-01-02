package com.marvin.workout;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

/** Minimal Spring Boot application used as context anchor for the module tests. */
@SpringBootApplication
class WorkoutTestApplication {

    /** Permits every request; the production chain lives in module {@code api}. */
    @Bean
    SecurityWebFilterChain workoutTestSecurityFilterChain(final ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(exchanges -> exchanges.anyExchange().permitAll())
                .build();
    }
}
