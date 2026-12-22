-- How long each person took to respond in a play-by-email game played to its end, for the average on his page: how often
-- the game came to him and he answered, and how long it waited for that in all. Written as the game ends, for whoever
-- held a seat and answered in it. V60, in Java, fills it for the games that ended before.
CREATE TABLE response_time
(
    game_bundle_id uuid    NOT NULL REFERENCES game_bundle (id),
    user_id        uuid    NOT NULL REFERENCES app_user (id),
    responses      integer NOT NULL CHECK (responses > 0),
    waited_seconds bigint  NOT NULL,
    PRIMARY KEY (game_bundle_id, user_id)
);

CREATE INDEX response_time_user ON response_time (user_id);
