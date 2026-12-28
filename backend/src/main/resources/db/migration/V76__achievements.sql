-- What each person earned by playing, in the shape of the backend's Achievements, written as a game ends for who held a seat
-- to its end. The games that ended before earn nothing by themselves: what the statistics count of them unlocks with the next
-- game each person completes.
ALTER TABLE app_user
    ADD COLUMN achievements jsonb NOT NULL DEFAULT '{}';
