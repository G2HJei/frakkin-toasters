-- Format 60 only adds types: the two alternate basestar damage tokens of the Ionian Nebula and the events of their
-- effects. No journal of format 59 names any of them, so every one is a journal of format 60 too, and the games
-- written in it move over instead of being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 60
WHERE format_version = 59;
