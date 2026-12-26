package com.example.loginapp.mail;

/** Sends an email. Swap LogMailer for a real provider (an email API) in a real product. */
public interface Mailer {
    void sendPasswordReset(String toEmail, String resetLink);
}
