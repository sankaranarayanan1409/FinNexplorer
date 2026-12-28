-- A held review waits for an admin and counts toward nothing until it is published.
CREATE TYPE reviewstatus AS ENUM ('PUBLISHED', 'HELD', 'REJECTED');

ALTER TABLE reviews ADD COLUMN status reviewstatus NOT NULL DEFAULT 'PUBLISHED';
ALTER TABLE reviews ADD COLUMN held_reason VARCHAR(100);
ALTER TABLE reviews_aud ADD COLUMN status reviewstatus;
ALTER TABLE reviews_aud ADD COLUMN held_reason VARCHAR(100);
