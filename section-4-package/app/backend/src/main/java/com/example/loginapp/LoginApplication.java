package com.example.loginapp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * The starting point. One jar does three jobs; the APP_ROLE environment variable picks which (pathway section 4):
 *   web      (default) the website and API: starts the web server, connects to the database, runs migrations
 *   worker   runs forever and sends queued emails; opens no port
 *   cleanup  deletes old password-reset tokens once, then exits (run it from a nightly cron job)
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class LoginApplication {
    public static void main(String[] args) {
        String role = System.getenv().getOrDefault("APP_ROLE", "web");
        SpringApplication app = new SpringApplication(LoginApplication.class);
        if (!role.equals("web")) {
            app.setWebApplicationType(WebApplicationType.NONE); // worker and cleanup open no port
        }
        app.setAdditionalProfiles("role-" + role);
        var context = app.run(args);
        if (role.equals("cleanup")) {
            System.exit(SpringApplication.exit(context)); // finish, and tell the platform it worked (exit code 0)
        }
    }
}
