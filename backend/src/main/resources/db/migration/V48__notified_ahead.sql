-- The seat's player was told by a push or an email that he can choose his cards ahead for a skill check, and did nothing
-- in the game since. Apart from notified_to_move, so he is told again once the check comes to him.
ALTER TABLE participant
    ADD COLUMN notified_ahead boolean NOT NULL DEFAULT false;

-- Until now the one flag stood for both: whom no game asks was told of the cards.
UPDATE participant p
SET notified_to_move = false,
    notified_ahead   = true
FROM game_bundle g
WHERE g.id = p.game_bundle_id
  AND p.notified_to_move
  AND p.player_number <> ALL (g.waiting_for_player_numbers);
