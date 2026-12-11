-- Format 56 only adds a component: a die roll's RollFor names what rolls the die (its source), which a journal of
-- format 55 leaves out and reads as none. Every journal of format 55 is one of format 56 too, so the games written in
-- it move over instead of being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 56
WHERE format_version = 55;
