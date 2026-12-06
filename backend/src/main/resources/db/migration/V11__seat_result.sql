-- How each seat of a finished game ended, for the players' histories, which mustn't replay games: the character it
-- played at the end (none before it picked one), and once the game was won, whether the seat was among the winners and
-- a Cylon. An abandoned game reveals nothing, so it has neither. The games of an older format, which can't be read any
-- more, have no rows.
CREATE TABLE seat_result
(
    game_bundle_id uuid    NOT NULL REFERENCES game_bundle (id),
    player_number  integer NOT NULL,
    character      text,
    won            boolean,
    cylon          boolean,
    PRIMARY KEY (game_bundle_id, player_number)
);

-- a user's history, and the play page's last game of his, which it asks for every few seconds
CREATE INDEX participant_user ON participant (user_id);
CREATE INDEX seat_holder_user ON seat_holder (user_id);
