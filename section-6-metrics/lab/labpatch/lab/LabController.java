package com.example.loginapp.lab;

import com.example.loginapp.user.User;
import com.example.loginapp.user.UserService;
import jakarta.persistence.EntityManager;
import java.security.Principal;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** SECTION 6 LAB: two pages with planted performance problems. Both need a logged-in user. */
@RestController
public class LabController {
    private final LoginEventRepository events;
    private final UserService users;
    private final EntityManager em;
    private final boolean nPlusOne;

    LabController(LoginEventRepository events, UserService users, EntityManager em,
                  @Value("${lab.n-plus-one:true}") boolean nPlusOne) {
        this.events = events; this.users = users; this.em = em; this.nPlusOne = nPlusOne;
    }

    /** "Your last 10 log-ins". PLANTED: login_events has no index on user_id (see V3), so this reads the whole table. */
    @GetMapping("/api/me/logins")
    public List<String> myLogins(Principal p) {
        Long id = users.byEmail(p.getName()).getId();
        return events.findTop10ByUserIdOrderByAtDesc(id).stream().map(e -> e.at.toString()).toList();
    }

    /** The newest 50 users and when each last logged in. PLANTED N+1 when lab.n-plus-one=true: 1 + 50 queries. */
    @GetMapping("/api/admin/recent-users")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> recentUsers() {
        List<User> recent = em.createQuery("select u from User u order by u.id desc", User.class).setMaxResults(50).getResultList();
        List<Map<String, Object>> out = new ArrayList<>();
        if (nPlusOne) {
            for (User u : recent) {
                String last = events.findTopByUserIdOrderByAtDesc(u.getId()).map(e -> e.at.toString()).orElse("never");
                out.add(Map.of("id", u.getId(), "lastLogin", last));
            }
        } else {
            Map<Long, String> latest = new HashMap<>();
            for (LoginEvent e : events.latestForUsers(recent.stream().map(User::getId).toList())) latest.put(e.userId, e.at.toString());
            for (User u : recent) out.add(Map.of("id", u.getId(), "lastLogin", latest.getOrDefault(u.getId(), "never")));
        }
        return out;
    }
}
