package com.example.loginapp.lab;

import com.example.loginapp.auth.LoginAttemptService;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** SECTION 6 LAB: a gauge for the size of the failed-login map, and scheduling for its clean-up. */
@Configuration
@EnableScheduling
public class LabMetrics {
    LabMetrics(MeterRegistry registry, LoginAttemptService attempts) {
        Gauge.builder("app.login.limiter.entries", attempts, LoginAttemptService::trackedEmails)
             .description("Emails held in memory by the failed-login counter").register(registry);
    }
}
