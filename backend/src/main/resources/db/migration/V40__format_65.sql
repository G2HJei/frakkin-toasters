-- Format 65 lets the players the rules name choose ships: GasGiantEvent names the viper the Admiral destroys,
-- DamageVipersEvent the CAG who picks the vipers of "Training a Rookie", and LaunchShipsEvent is one basestar's part of
-- the current player's choice when there are too few raiders. A journal of format 64 holds the first two events without
-- the new fields, which read as no viper and as the acting player. Every journal of format 64 is one of format 65 too,
-- so the games written in it move over instead of being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 65
WHERE format_version = 64;
