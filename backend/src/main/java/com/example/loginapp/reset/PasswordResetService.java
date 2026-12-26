package com.example.loginapp.reset;

import com.example.loginapp.config.AppProperties;
import com.example.loginapp.mail.Mailer;
import com.example.loginapp.user.Emails;
import com.example.loginapp.user.User;
import com.example.loginapp.user.UserRepository;
import com.example.loginapp.web.ApiException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordResetService {

    private final SecureRandom random = new SecureRandom();   // a cryptographic random generator, not java.util.Random
    private final UserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final Mailer mailer;
    private final Clock clock;
    private final Duration ttl;
    private final String linkBase;

    public PasswordResetService(UserRepository users, PasswordResetTokenRepository tokens,
                                PasswordEncoder passwordEncoder, Mailer mailer, Clock clock, AppProperties props) {
        this.users = users;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.mailer = mailer;
        this.clock = clock;
        this.ttl = props.reset().tokenTtl();
        this.linkBase = props.resetLinkBase();
    }

    /** Always succeeds from the caller's view, so the answer never reveals whether the email has an account. */
    @Transactional
    public void requestReset(String email) {
        Optional<User> user = users.findByEmail(Emails.normalise(email));
        if (user.isEmpty()) {
            return;
        }
        byte[] raw = new byte[32];
        random.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        Instant now = Instant.now(clock);
        tokens.save(new PasswordResetToken(user.get().getId(), sha256(token), now.plus(ttl), now));
        mailer.sendPasswordReset(user.get().getEmail(), linkBase + "/reset-password.html?token=" + token);
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        Instant now = Instant.now(clock);
        PasswordResetToken t = tokens.findByTokenHash(sha256(token))
                .filter(x -> x.getUsedAt() == null && now.isBefore(x.getExpiresAt()))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "invalid_or_expired_token"));
        User u = users.findById(t.getUserId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "invalid_or_expired_token"));
        u.setPasswordHash(passwordEncoder.encode(newPassword));
        tokens.markAllUsed(u.getId(), now);
    }

    static String sha256(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
