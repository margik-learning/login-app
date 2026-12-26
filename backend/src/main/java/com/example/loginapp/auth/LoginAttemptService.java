package com.example.loginapp.auth;

import com.example.loginapp.config.AppProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * Counts failed log-ins per email. After maxFailures inside the window, that email is blocked
 * until the oldest failure is older than the window.
 *
 * Kept in memory: simple, but each running copy of the app counts on its own, and a restart forgets.
 * With several copies, keep the counts in a shared store (the database or Redis) instead.
 */
@Service
public class LoginAttemptService {

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();
    private final int maxFailures;
    private final Duration window;
    private final Clock clock;

    public LoginAttemptService(AppProperties props, Clock clock) {
        this.maxFailures = props.login().maxFailures();
        this.window = props.login().window();
        this.clock = clock;
    }

    public void recordFailure(String email) {
        Deque<Instant> q = failures.computeIfAbsent(email, k -> new ArrayDeque<>());
        synchronized (q) {
            prune(q);
            q.addLast(Instant.now(clock));
        }
    }

    public void recordSuccess(String email) {
        failures.remove(email);
    }

    public boolean isBlocked(String email) {
        return secondsUntilUnblocked(email) > 0;
    }

    /** 0 when not blocked; otherwise how long until one more attempt is allowed. */
    public long secondsUntilUnblocked(String email) {
        Deque<Instant> q = failures.get(email);
        if (q == null) {
            return 0;
        }
        synchronized (q) {
            prune(q);
            if (q.size() < maxFailures) {
                return 0;
            }
            Instant freeAt = q.peekFirst().plus(window);
            return Math.max(1, Duration.between(Instant.now(clock), freeAt).toSeconds());
        }
    }

    private void prune(Deque<Instant> q) {
        Instant cutoff = Instant.now(clock).minus(window);
        while (!q.isEmpty() && !q.peekFirst().isAfter(cutoff)) {
            q.pollFirst();
        }
    }
}
