-- What each person's games add up to, by objective and by practice or regular game, and the same for the whole site, which
-- counts a game once however many played it. Only counts, in the shape of the backend's Statistics: a count of nothing is
-- left out. Written as a game ends, for whoever held a seat, and as a sandbox is created. V74, in Java, fills them for the
-- games that ended before.
ALTER TABLE app_user
    ADD COLUMN statistics jsonb NOT NULL DEFAULT '{}';

CREATE TABLE site_statistics
(
    only_row   boolean PRIMARY KEY DEFAULT true CHECK (only_row),
    statistics jsonb NOT NULL DEFAULT '{}'
);

INSERT INTO site_statistics DEFAULT VALUES;
