-- What a player writes down for himself in a game, apart from its journal: it is not game state. They are the user's,
-- not the seat's, so whoever takes his seat after him doesn't read them.
CREATE TABLE player_notes
(
    game_bundle_id uuid NOT NULL REFERENCES game_bundle (id),
    user_id        uuid NOT NULL REFERENCES app_user (id),
    text           text NOT NULL,
    PRIMARY KEY (game_bundle_id, user_id)
);
