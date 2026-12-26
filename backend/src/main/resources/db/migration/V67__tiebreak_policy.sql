-- "Keep first" becomes everyone's tiebreak policy, the recommended one (PassModes.RECOMMENDED, which AutoPassMigrationTest
-- holds this to): the current player keeps the tied interrupt card of the closest other player in turn order without
-- being asked. Every user's defaults get it, the bots' included, and every seat of every game, on top of their own
-- toggles: no key asks, so without this they would all go on asking.
UPDATE app_user
SET auto_pass = auto_pass || '{"TiebreakPolicy": "KEEP_FIRST"}'::jsonb;

UPDATE participant
SET auto_pass = auto_pass || '{"TiebreakPolicy": "KEEP_FIRST"}'::jsonb;
