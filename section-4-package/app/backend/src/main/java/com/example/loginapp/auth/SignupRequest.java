package com.example.loginapp.auth;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;

/** The JSON body of POST /api/auth/signup. The annotations are checked before our code runs. */
public record SignupRequest(
        @NotBlank(message = "Enter your email address.")
        @Email(message = "This does not look like an email address.")
        @Size(max = 254, message = "Email addresses are at most 254 characters.")
        String email,

        @NotBlank(message = "Choose a password.")
        @Size(min = 15, max = 64, message = "Use 15 to 64 characters. A few unrelated words work well.")
        String password,

        @NotBlank(message = "Enter the name we should show.")
        @Size(max = 50, message = "Use at most 50 characters.")
        String displayName) {

    /** BCrypt only reads the first 72 bytes. Letters like é or emoji take 2 to 4 bytes each. */
    @AssertTrue(message = "This password is too long once encoded. Use fewer special characters.")
    public boolean isPasswordWithinBcryptLimit() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
