-- Creates 5,000 test users, user1@example.com to user5000@example.com, for load tests.
-- First sign up ONE user through the app with email seed@example.com and password
-- "correct horse battery staple". This file copies that user's password hash, so every test user
-- has the same password and nobody has to type a hash by hand. Run it twice and nothing changes.
INSERT INTO users (email, password_hash, display_name)
SELECT 'user' || g || '@example.com',
       (SELECT password_hash FROM users WHERE email = 'seed@example.com'),
       'User ' || g
FROM generate_series(1, 5000) AS g
ON CONFLICT (email) DO NOTHING;

SELECT count(*) AS users_now FROM users;
