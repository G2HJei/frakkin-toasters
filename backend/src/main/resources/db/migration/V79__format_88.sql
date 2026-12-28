-- Format 88 adds the player who starts as a Cylon in a practice game (GameOptions.startingCylon), whom the games of
-- before leave out.
UPDATE game_bundle
SET format_version = 88
WHERE format_version = 87;
