package com.example.loginapp.background;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Runs only when APP_ROLE=worker (pathway section 4). Every 5 seconds it takes up to 10 unsent emails and "sends" them (logs them). */
@Component
@Profile("role-worker")
public class EmailWorker {
    private static final Logger log = LoggerFactory.getLogger(EmailWorker.class);
    private final JdbcTemplate db;

    public EmailWorker(JdbcTemplate db) {
        this.db = db;
    }

    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void sendPending() {
        // SKIP LOCKED lets two workers run side by side without sending the same email twice
        var rows = db.queryForList("""
                SELECT id, to_email, subject FROM email_outbox
                WHERE sent_at IS NULL ORDER BY id LIMIT 10 FOR UPDATE SKIP LOCKED""");
        for (var row : rows) {
            log.info("sending email id={} to={} subject={}", row.get("id"), row.get("to_email"), row.get("subject"));
            db.update("UPDATE email_outbox SET sent_at = now() WHERE id = ?", row.get("id"));
        }
    }
}
