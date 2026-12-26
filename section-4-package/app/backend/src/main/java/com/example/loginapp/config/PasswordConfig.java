package com.example.loginapp.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * The password hasher. It is not in SecurityConfig, because UserService needs it in every role, also in the worker
 * and the cleanup job, which skip SecurityConfig (section 4).
 */
@Configuration
public class PasswordConfig {
    /** {bcrypt} hashes by default, and old hashes still work if the default ever changes. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
