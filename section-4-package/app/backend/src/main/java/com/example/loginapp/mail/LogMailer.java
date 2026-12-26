package com.example.loginapp.mail;

import com.example.loginapp.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * A pretend mailer: writes the email to the log instead of sending it. The link is a secret (anyone
 * holding it can set the password), so it is logged only when app.mail.log-links=true (the dev profile).
 */
@Component
public class LogMailer implements Mailer {
    private static final Logger log = LoggerFactory.getLogger(LogMailer.class);
    private final boolean logLinks;

    public LogMailer(AppProperties props) {
        this.logLinks = props.mail().logLinks();
    }

    @Override
    public void sendPasswordReset(String toEmail, String resetLink) {
        if (logLinks) {
            log.info("[pretend email] To: {} | Reset your password: {}", toEmail, resetLink);
        } else {
            log.info("[pretend email] Password reset requested; link not logged (app.mail.log-links=false)");
        }
    }
}
