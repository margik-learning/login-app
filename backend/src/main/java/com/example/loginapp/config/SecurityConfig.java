package com.example.loginapp.config;

import com.example.loginapp.auth.LoginHandlers;
import com.example.loginapp.web.JsonWriter;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Every security rule of the app in one place. Most of the protection is Spring Security's own:
 * we switch features on and tell it our URLs; we do not write the checks ourselves.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, LoginHandlers loginHandlers, JsonWriter json,
                                           AppProperties props) throws Exception {
        http
            // Who may call what. Pages and files are public; the profile API needs a logged-in user.
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**", "/actuator/health/**", "/actuator/info", "/error").permitAll()
                .requestMatchers("/api/**", "/actuator/**").authenticated()
                .anyRequest().permitAll())

            // Log in: Spring Security reads email and password from the form body, checks the BCrypt hash,
            // starts a new session (new session id, against session fixation) and renews the CSRF token.
            .formLogin(form -> form
                .loginProcessingUrl("/api/auth/login")
                .usernameParameter("email")
                .passwordParameter("password")
                .successHandler(loginHandlers)
                .failureHandler(loginHandlers))

            // Log out: ends the session and clears the security context. Answers 204 No Content.
            .logout(logout -> logout
                .logoutUrl("/api/auth/logout")
                .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))

            // Not logged in on a private URL: 401 JSON, not a redirect to a login page.
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, e) -> json.write(res, 401, Map.of("error", "not_logged_in")))
                .accessDeniedHandler((req, res, e) -> json.write(res, 403, Map.of("error", "forbidden"))))

            // CSRF protection stays ON (the default). The frontend sends the token from /api/auth/csrf.
            .csrf(Customizer.withDefaults())

            // CORS only matters when the frontend lives on another domain (see APP_FRONTEND_ORIGIN).
            .cors(Customizer.withDefaults())

            // Extra browser protections on top of Spring Security's default headers.
            .headers(h -> h.contentSecurityPolicy(csp -> csp.policyDirectives(
                "default-src 'self'; frame-ancestors 'none'; form-action 'self'; base-uri 'self'")));
        return http.build();
    }

    /** {bcrypt} hashes by default, and old hashes still work if the default ever changes. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(AppProperties props) {
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        String origin = props.frontendOrigin();
        if (origin != null && !origin.isBlank()) {
            CorsConfiguration c = new CorsConfiguration();
            c.setAllowedOrigins(List.of(origin.trim()));        // one exact origin, never "*" with cookies
            c.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
            c.setAllowedHeaders(List.of("Content-Type", "X-CSRF-TOKEN"));
            c.setAllowCredentials(true);                          // let the browser send the session cookie
            c.setMaxAge(3600L);
            source.registerCorsConfiguration("/api/**", c);
        }
        return source;
    }
}
