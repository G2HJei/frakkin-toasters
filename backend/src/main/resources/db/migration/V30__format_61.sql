-- Format 61 only adds types: the Crossroads phase of the Ionian Nebula, its Trial and the elimination of a player, with
-- their facts and events. No journal of format 60 names any of them, so every one is a journal of format 61 too, and the
-- games written in it move over instead of being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 61
WHERE format_version = 60;
