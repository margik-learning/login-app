package com.example.loginapp.background;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Runs only when APP_ROLE=cleanup (pathway section 4): deletes reset tokens that expired or were used more than a day ago, then the app exits. */
@Component
@Profile("role-cleanup")
public class TokenCleanup implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(TokenCleanup.class);
    private final JdbcTemplate db;

    public TokenCleanup(JdbcTemplate db) {
        this.db = db;
    }

    @Override
    public void run(String... args) {
        int deleted = db.update("""
                DELETE FROM password_reset_tokens
                WHERE expires_at < now() - interval '1 day' OR used_at < now() - interval '1 day'""");
        log.info("cleanup finished: deleted {} old password-reset tokens", deleted);
    }
}
