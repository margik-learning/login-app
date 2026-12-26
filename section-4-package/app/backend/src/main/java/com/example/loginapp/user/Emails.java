package com.example.loginapp.user;

import java.util.Locale;

/** Emails are stored in lower case, so "Asha@Example.com" and "asha@example.com" are one account. */
public final class Emails {
    private Emails() { }

    public static String normalise(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
