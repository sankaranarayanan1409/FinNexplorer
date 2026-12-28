-- There is no screen to make an admin. Set it by hand:
--   UPDATE users SET is_admin = TRUE WHERE email = '...';
ALTER TABLE users ADD COLUMN is_admin BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE users_aud ADD COLUMN is_admin BOOLEAN;
