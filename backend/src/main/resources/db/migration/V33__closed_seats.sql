-- The seats the host closed in a lobby (Lobby.closeSeats): it takes 7 players less these. They are its highest free
-- seats, so the count says which. The start closes the seats up, after which player_count is the game's seats.
ALTER TABLE game_bundle
    ADD COLUMN closed_seats integer NOT NULL DEFAULT 0;
