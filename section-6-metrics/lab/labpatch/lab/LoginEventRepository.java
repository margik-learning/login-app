package com.example.loginapp.lab;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LoginEventRepository extends JpaRepository<LoginEvent, Long> {
    List<LoginEvent> findTop10ByUserIdOrderByAtDesc(Long userId);

    Optional<LoginEvent> findTopByUserIdOrderByAtDesc(Long userId);

    /**
     * The fix for the N+1 page: one query (one trip to the database) returns the latest log-in of every user asked for.
     * For each user, the lateral subquery reads only that user's newest row, which the index (user_id, at desc) finds
     * directly. An earlier version used "select distinct on (user_id) ... order by user_id, at desc": it read every
     * event of the 50 users and sorted them, and with the index it was slower than the 50 small queries.
     */
    @Query(value = "select e.* from users u cross join lateral (select * from login_events le where le.user_id = u.id"
            + " order by le.at desc limit 1) e where u.id in (:ids)", nativeQuery = true)
    List<LoginEvent> latestForUsers(List<Long> ids);
}
