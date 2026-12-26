-- SECTION 6 LAB: one row per successful log-in.
-- PLANTED PROBLEM: no index on user_id, so "the last log-ins of one user" must read the whole table.
CREATE TABLE login_events (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT NOT NULL REFERENCES users(id),
    at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    user_agent VARCHAR(300)
);
