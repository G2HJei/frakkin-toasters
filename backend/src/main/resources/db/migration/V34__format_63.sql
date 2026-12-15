-- Format 63 only adds types: the FAQ's rulings ("For Love" on a paid discard, the order of two rerolls, "Moral Compass"
-- after "Choose a Different Path", "Can Damage Galactica" with Pegasus' pile) and an execution's hand discarded before,
-- which a journal of format 62 leaves out as false. Every journal of format 62 is one of format 63 too, so the games
-- written in it move over instead of being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 63
WHERE format_version = 62;
