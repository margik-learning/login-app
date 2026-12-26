package com.example.loginapp.user;

import java.time.Instant;

/** What the API sends back about a user. Note: no password hash, ever. */
public record UserResponse(Long id, String email, String displayName, Instant createdAt) {
    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getEmail(), u.getDisplayName(), u.getCreatedAt());
    }
}
