-- Format 75 adds WaitRevealed, the trace the host leaves in the log when he tells the table whom a secret pause waits
-- for. No stored type changes, so every journal of format 74 is one of format 75 too, and the games written in it move
-- over instead of being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 75
WHERE format_version = 74;
