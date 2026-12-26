package com.example.loginapp;

import com.example.loginapp.mail.Mailer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** A mailer that remembers links instead of logging them, and a clock the tests can move forward. */
@TestConfiguration(proxyBeanMethods = false)
public class TestSupport {

    public static class RecordingMailer implements Mailer {
        public final List<String> links = new ArrayList<>();

        @Override
        public void sendPasswordReset(String toEmail, String resetLink) {
            links.add(resetLink);
        }
    }

    public static class MovableClock extends Clock {
        private Instant now = Instant.parse("2026-12-17T10:00:00Z");

        public void advance(Duration d) { now = now.plus(d); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Bean
    @Primary
    RecordingMailer recordingMailer() {
        return new RecordingMailer();
    }

    @Bean
    @Primary
    MovableClock movableClock() {
        return new MovableClock();
    }
}
