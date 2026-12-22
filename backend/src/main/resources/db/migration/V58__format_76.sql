-- Format 76 adds TimeAdded, the trace a live game's added time leaves in the log. No stored type changes, so every
-- journal of format 75 is one of format 76 too, and the games written in it move over instead of being abandoned at the
-- deploy.
UPDATE game_bundle
SET format_version = 76
WHERE format_version = 75;
