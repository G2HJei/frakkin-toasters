-- Whether the input the game waits for is secret: the games' list names whom a running game waits for, as its table
-- does, but never who is asked in secret. Nothing says which the running games from before have, so they count as secret
-- until their next move.
ALTER TABLE game_bundle
    ADD COLUMN waiting_in_secret boolean NOT NULL DEFAULT true;
