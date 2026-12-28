-- The player of a practice game's lobby whom the host has start as a Cylon (Lobby.startingCylon), one in a game at most.
-- With the player, not the seat: the start closes the seats up.
ALTER TABLE participant
    ADD COLUMN starting_cylon boolean NOT NULL DEFAULT false;
