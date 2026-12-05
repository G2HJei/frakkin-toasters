-- The Objective Card the game is played with, chosen by the host in the lobby. The games from before are Kobol.
ALTER TABLE game_bundle
    ADD COLUMN objective varchar(16) NOT NULL DEFAULT 'KOBOL';
