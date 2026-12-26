package com.example.loginapp.user;

import com.example.loginapp.web.ApiException;
import java.time.Clock;
import java.time.Instant;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final JdbcTemplate jdbc;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder, Clock clock, JdbcTemplate jdbc) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.jdbc = jdbc;
    }

    /** Sign up: check the email is free, hash the password, save the user. */
    @Transactional
    public User register(String email, String rawPassword, String displayName) {
        String normalised = Emails.normalise(email);
        if (users.existsByEmail(normalised)) {
            throw new ApiException(HttpStatus.CONFLICT, "email_taken");
        }
        String hash = passwordEncoder.encode(rawPassword);   // BCrypt with a fresh random salt
        try {
            User saved = users.saveAndFlush(new User(normalised, hash, displayName.trim(), Instant.now(clock)));
            // Section 4: queue a welcome email in the same transaction; the worker (APP_ROLE=worker) sends it later,
            // so a slow email provider never slows down sign-up.
            jdbc.update("INSERT INTO email_outbox (to_email, subject, body) VALUES (?, ?, ?)",
                    normalised, "Welcome to the login app", "Hello " + saved.getDisplayName() + ", your account is ready.");
            return saved;
        } catch (DataIntegrityViolationException e) {
            // Two sign-ups with the same email at the same moment: the database's UNIQUE rule catches the second one.
            throw new ApiException(HttpStatus.CONFLICT, "email_taken");
        }
    }

    @Transactional(readOnly = true)
    public User byEmail(String email) {
        return users.findByEmail(Emails.normalise(email))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "not_logged_in"));
    }

    @Transactional
    public User changeDisplayName(String email, String displayName) {
        User u = byEmail(email);
        u.setDisplayName(displayName.trim());
        return u;
    }
}
