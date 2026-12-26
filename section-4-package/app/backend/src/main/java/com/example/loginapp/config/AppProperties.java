package com.example.loginapp.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Our own settings, read from application.properties (keys that start with "app.").
 * Each one can be overridden by an environment variable, for example APP_FRONTEND_ORIGIN.
 */
@ConfigurationProperties("app")
public record AppProperties(
        String frontendOrigin,      // exact origin allowed to call the API from another domain; empty = nobody
        String resetLinkBase,       // start of the link put in password-reset emails
        Login login,
        Reset reset,
        Mail mail) {

    public record Login(int maxFailures, Duration window) { }

    public record Reset(Duration tokenTtl) { }

    public record Mail(boolean logLinks) { }
}
