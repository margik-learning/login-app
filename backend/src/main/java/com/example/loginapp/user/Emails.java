package com.example.loginapp.user;

import java.util.Locale;

/** Emails are stored in lower case, so "Asha@Example.com" and "asha@example.com" are one account. */
public final class Emails {
    private Emails() { }

    public static String normalise(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    /** For logs: "asha@example.com" becomes "a***@example.com", enough to find a case, not a full address. */
    public static String mask(String email) {
        String e = normalise(email);
        int at = e.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        return e.charAt(0) + "***" + e.substring(at);
    }
}
