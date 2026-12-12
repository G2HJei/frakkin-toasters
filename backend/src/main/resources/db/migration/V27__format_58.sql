-- Format 58 only adds types: the trauma tokens of the Ionian Nebula, their facts, and the events that draw, discard
-- and set them. No journal of format 57 names any of them, so every one is a journal of format 58 too, and the games
-- written in it move over instead of being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 58
WHERE format_version = 57;
