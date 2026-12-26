package com.example.loginapp.user;

import com.example.loginapp.auth.LoginAttemptService;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Spring Security calls this during log in to fetch the user by email. Spring Security then compares
 * the typed password with the stored hash itself; we never compare passwords by hand.
 */
@Service
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository users;
    private final LoginAttemptService attempts;

    public AppUserDetailsService(UserRepository users, LoginAttemptService attempts) {
        this.users = users;
        this.attempts = attempts;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        String normalised = Emails.normalise(email);
        User u = users.findByEmail(normalised).orElseThrow(() -> new UsernameNotFoundException("not found"));
        return org.springframework.security.core.userdetails.User
                .withUsername(u.getEmail())
                .password(u.getPasswordHash())
                .roles("USER")
                // A blocked account is "locked": Spring Security refuses it BEFORE comparing the password,
                // so even the right password does not work during a block. LoginHandlers answers 429.
                .accountLocked(attempts.isBlocked(normalised))
                .build();
    }
}
