package com.example.loginapp.lab;

import jakarta.persistence.*;
import java.time.Instant;

/** SECTION 6 LAB: one row per successful log-in, for "my recent logins" and the admin page. */
@Entity
@Table(name = "login_events")
public class LoginEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(name = "user_id", nullable = false) Long userId;
    @Column(name = "at", nullable = false) Instant at = Instant.now();
    @Column(name = "user_agent", length = 300) String userAgent;
}
