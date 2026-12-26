-- Format 83 adds the option "Instant interrupt cards" (GameOptions.instantInterrupts) to GameStarted. A journal of format
-- 82 leaves it out, which reads as off: a started game goes on by the rules it began with, and so does its rematch. The
-- option is on in a new lobby, so an open one gets it too (GameOptions.LOBBY).
UPDATE game_bundle
SET options = options || '{"instantInterrupts": true}'
WHERE status = 'LOBBY';

UPDATE game_bundle
SET format_version = 83
WHERE format_version = 82;
