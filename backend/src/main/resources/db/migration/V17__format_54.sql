-- Format 54 only adds a journal entry (AutoPassed), so every journal of format 53 is one of format 54 too: the games
-- written in it move over, instead of being abandoned at the deploy. Lobbies have no format, older ones stay as they
-- are.
UPDATE game_bundle
SET format_version = 54
WHERE format_version = 53;
