-- A set of decisions asks several players at once (an interrupt window, the cards played before a skill check).
ALTER TABLE game_bundle
    ADD COLUMN waiting_for_player_numbers integer[] NOT NULL DEFAULT '{}';

UPDATE game_bundle
SET waiting_for_player_numbers = ARRAY [waiting_for_player_number]
WHERE waiting_for_player_number IS NOT NULL;

ALTER TABLE game_bundle
    DROP COLUMN waiting_for_player_number;
