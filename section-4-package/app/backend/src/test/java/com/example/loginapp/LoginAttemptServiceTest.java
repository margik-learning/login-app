package com.example.loginapp;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.loginapp.auth.LoginAttemptService;
import com.example.loginapp.config.AppProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;

/** A plain unit test: no Spring, no database, runs in milliseconds. */
class LoginAttemptServiceTest {

    TestSupport.MovableClock clock = new TestSupport.MovableClock();
    LoginAttemptService attempts = new LoginAttemptService(
            new AppProperties("", "", new AppProperties.Login(5, Duration.ofMinutes(15)), null, null), clock);

    @Test
    void blocksAfterFiveFailuresAndFreesAfterTheWindow() {
        for (int i = 0; i < 4; i++) attempts.recordFailure("a@x.com");
        assertThat(attempts.isBlocked("a@x.com")).isFalse();
        attempts.recordFailure("a@x.com");
        assertThat(attempts.isBlocked("a@x.com")).isTrue();
        assertThat(attempts.secondsUntilUnblocked("a@x.com")).isEqualTo(900);
        clock.advance(Duration.ofMinutes(15));
        assertThat(attempts.isBlocked("a@x.com")).isFalse();
    }

    @Test
    void successClearsTheCount() {
        for (int i = 0; i < 4; i++) attempts.recordFailure("b@x.com");
        attempts.recordSuccess("b@x.com");
        attempts.recordFailure("b@x.com");
        assertThat(attempts.isBlocked("b@x.com")).isFalse();
    }

    @Test
    void emailsAreCountedSeparately() {
        for (int i = 0; i < 5; i++) attempts.recordFailure("c@x.com");
        assertThat(attempts.isBlocked("d@x.com")).isFalse();
    }
}
