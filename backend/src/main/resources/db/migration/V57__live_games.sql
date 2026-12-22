-- The host picks in the lobby how a game is played: by email (PBEM), at any pace as every game before, or live, with a
-- clock of so many minutes for each player's whole game. A practice game is always PBEM.
ALTER TABLE game_bundle
    ADD COLUMN pace               text    NOT NULL DEFAULT 'PBEM' CHECK (pace IN ('PBEM', 'LIVE')),
    ADD COLUMN minutes_per_player integer NOT NULL DEFAULT 60 CHECK (minutes_per_player IN (30, 60, 120, 180)),
    -- A running live game's clock, in milliseconds by seat: what each seat has left, and what the others are shown of it,
    -- which hides whom a secret pause asks. None before the start, nor in a PBEM game.
    ADD COLUMN time_left          bigint[],
    ADD COLUMN time_shown         bigint[],
    ADD CONSTRAINT game_bundle_practice_pace_check CHECK (NOT practice OR pace = 'PBEM');

-- The players of a live game vote for more time.
ALTER TABLE vote
    DROP CONSTRAINT vote_kind_check;
ALTER TABLE vote
    ADD CONSTRAINT vote_kind_check CHECK (kind IN ('VACATE', 'ABANDON', 'EXTRA_TIME'));

-- A player of a live game who runs out of time loses his seat.
ALTER TABLE seat_holder
    DROP CONSTRAINT seat_holder_reason_check;
ALTER TABLE seat_holder
    ADD CONSTRAINT seat_holder_reason_check
        CHECK (reason IN ('LEFT', 'VOTED_OUT', 'KICKED', 'BANNED', 'REMOVED', 'TIMED_OUT'));
ALTER TABLE chat_message
    DROP CONSTRAINT chat_message_seat_change_check;
ALTER TABLE chat_message
    ADD CONSTRAINT chat_message_seat_change_check
        CHECK (seat_change IN ('TOOK', 'LEFT', 'VOTED_OUT', 'KICKED', 'BANNED', 'REMOVED', 'TIMED_OUT'));
