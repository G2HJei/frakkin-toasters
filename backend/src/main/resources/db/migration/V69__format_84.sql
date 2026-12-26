-- Format 84 turns the option "Instant interrupt cards" (instantInterrupts, V68) around: "Wait for interrupt cards"
-- (GameOptions.waitForInterrupts), which is off by default. A game keeps the rules it began with, and so does its
-- rematch: one with instant cards has neither option now, any other one waits, as all did before format 83.
UPDATE journal_entry
SET entry = jsonb_set(entry, '{fact,options}', CASE
    WHEN entry #> '{fact,options,instantInterrupts}' IS NOT NULL THEN (entry #> '{fact,options}') - 'instantInterrupts'
    ELSE coalesce(entry #> '{fact,options}', '{}') || '{"waitForInterrupts": true}'
    END)
WHERE entry ->> 'kind' = 'FactRecorded'
  AND entry -> 'fact' ->> 'kind' = 'GameFact.GameStarted'
  AND game_bundle_id IN (SELECT id FROM game_bundle WHERE format_version = 83);

UPDATE game_bundle
SET options = CASE
    WHEN options -> 'instantInterrupts' IS NOT NULL THEN options - 'instantInterrupts'
    ELSE options || '{"waitForInterrupts": true}'
    END;

UPDATE game_bundle
SET format_version = 84
WHERE format_version = 83;
