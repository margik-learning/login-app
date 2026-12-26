package com.example.loginapp.auth;

import com.example.loginapp.user.Emails;
import com.example.loginapp.user.UserResponse;
import com.example.loginapp.user.UserService;
import com.example.loginapp.web.JsonWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/** What Spring Security's log-in sends back: JSON instead of the default redirects to HTML pages. */
@Component
public class LoginHandlers implements AuthenticationSuccessHandler, AuthenticationFailureHandler {

    private static final Logger log = LoggerFactory.getLogger(LoginHandlers.class);

    private final LoginAttemptService attempts;
    private final UserService users;
    private final JsonWriter json;

    public LoginHandlers(LoginAttemptService attempts, UserService users, JsonWriter json) {
        this.attempts = attempts;
        this.users = users;
        this.json = json;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest req, HttpServletResponse res, Authentication auth)
            throws IOException {
        attempts.recordSuccess(auth.getName());
        log.info("login ok user={} ip={}", Emails.mask(auth.getName()), req.getRemoteAddr());
        json.write(res, 200, UserResponse.from(users.byEmail(auth.getName())));
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest req, HttpServletResponse res, AuthenticationException ex)
            throws IOException {
        String email = Emails.normalise(req.getParameter("email"));
        // Blocked emails get 429 whatever the password was. Spring Security wraps the LockedException that
        // AppUserDetailsService throws, so we ask the counter directly instead of checking the exception type.
        if (attempts.isBlocked(email)) {
            long wait = attempts.secondsUntilUnblocked(email);
            log.warn("login blocked user={} ip={} retryAfter={}s", Emails.mask(email), req.getRemoteAddr(), wait);
            res.setHeader("Retry-After", String.valueOf(wait));
            json.write(res, 429, Map.of("error", "too_many_attempts", "retryAfterSeconds", wait));
            return;
        }
        if (ex instanceof InternalAuthenticationServiceException) {
            // Something broke (for example the database is down): not the user's fault, so not counted.
            log.error("login error user={} ip={}", Emails.mask(email), req.getRemoteAddr(), ex);
            json.write(res, 500, Map.of("error", "server_error"));
            return;
        }
        attempts.recordFailure(email);
        // Never log the password. The email is masked: logs are read by many people and kept a long time.
        log.info("login failed user={} ip={}", Emails.mask(email), req.getRemoteAddr());
        // The same answer for "no such email" and "wrong password", so nobody can test which emails exist.
        json.write(res, 401, Map.of("error", "bad_credentials"));
    }
}
