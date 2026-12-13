-- Format 62 only adds a type: the sandbox's setup that adds a destination to those reached, without a jump. No journal
-- of format 61 names it, so every one is a journal of format 62 too, and the games written in it move over instead of
-- being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 62
WHERE format_version = 61;
