-- Format 78 only adds: who rolls a die, in the window before the roll, its DieRollStarted and an attack on a Cylon ship
-- (roller), which a journal of format 77 leaves out and reads as the acting player, and DieRollerChanged. Every journal
-- of format 77 is one of format 78 too, so the games written in it move over instead of being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 78
WHERE format_version = 77;
