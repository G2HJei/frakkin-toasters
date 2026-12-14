-- A practice game: hosted with "Practice vs bots" (Lobby.practice), or a rematch of one. The play page's all games hide
-- them unless asked. Nothing recorded the games from before, so a standard game whose name says "practice", in any case,
-- is one.
ALTER TABLE game_bundle
    ADD COLUMN practice boolean NOT NULL DEFAULT false;

UPDATE game_bundle
SET practice = true
WHERE mode = 'STANDARD'
  AND name ILIKE '%practice%';
