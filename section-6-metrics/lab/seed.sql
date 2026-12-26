-- Fills the lab database. start.sh runs it once. Never run it on a database you want to keep: it empties the tables.
-- Users: user1@example.com to user2000@example.com, all with the password "correct horse battery staple".
truncate users restart identity cascade;
create extension if not exists pgcrypto;
insert into users (email, password_hash, display_name)
  select 'user' || g || '@example.com', h.hash, 'User ' || g
  from generate_series(1, 2000) g,
       (select '{bcrypt}' || crypt('correct horse battery staple', gen_salt('bf', 10)) as hash offset 0) h;
insert into login_events (user_id, at, user_agent)
  select 1 + (g % 2000), now() - (g || ' seconds')::interval, 'Mozilla/5.0'
  from generate_series(1, 1000000) g;
analyze;
