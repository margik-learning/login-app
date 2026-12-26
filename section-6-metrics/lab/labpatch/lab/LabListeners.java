package com.example.loginapp.lab;

import com.example.loginapp.user.UserService;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import io.micrometer.core.instrument.MeterRegistry;

/** SECTION 6 LAB: records each log-in in login_events and counts successes and failures as metrics.
 * (Section 1's LoginHandlers already logs every attempt with a masked email.) */
@Component
public class LabListeners {
    private static final Logger log = LoggerFactory.getLogger(LabListeners.class);
    private final LoginEventRepository events;
    private final UserService users;
    private final MeterRegistry registry;

    LabListeners(LoginEventRepository events, UserService users, MeterRegistry registry) {
        this.events = events; this.users = users; this.registry = registry;
    }

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent e) {
        LoginEvent ev = new LoginEvent();
        ev.userId = users.byEmail(e.getAuthentication().getName()).getId();
        HttpServletRequest req = currentRequest();
        ev.userAgent = req == null ? null : trim(req.getHeader("User-Agent"));
        events.save(ev);
        registry.counter("app.logins", "outcome", "success").increment();
    }

    @EventListener
    public void onFailure(AbstractAuthenticationFailureEvent e) {
        String reason = e.getClass().getSimpleName().replace("AuthenticationFailure", "").replace("Event", "");
        registry.counter("app.logins", "outcome", "failed").increment();
    }

    static HttpServletRequest currentRequest() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a ? a.getRequest() : null;
    }

    static String trim(String s) { return s == null ? null : s.substring(0, Math.min(300, s.length())); }

    static String hash(String email) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(email.toLowerCase().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d, 0, 4);
        } catch (Exception ex) { return "?"; }
    }
}
