-- Format 57 only adds a constant: the Ionian Nebula Objective Card, which no journal of format 56 names. Every journal
-- of format 56 is one of format 57 too, so the games written in it move over instead of being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 57
WHERE format_version = 56;
