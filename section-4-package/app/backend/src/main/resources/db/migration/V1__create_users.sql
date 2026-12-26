-- The users table. Flyway runs this once and records it in flyway_schema_history.
CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         VARCHAR(254) NOT NULL UNIQUE,   -- stored in lower case by the app
    password_hash VARCHAR(100) NOT NULL,          -- {bcrypt}$2a$10$... never the password itself
    display_name  VARCHAR(50)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
