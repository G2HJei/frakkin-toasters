-- Format 74 names who placed the trauma token an ally encounter reveals (AllyFact.AllyEncountered's placedBy), so the
-- log can say it. A stored encounter takes it from the latest earlier TokenPlacedOnAlly of its ally in the same game: an
-- ally is placed once, and its token stays until it leaves. A pool token's placement holds no placedBy, nor an
-- encounter of an ally without a token, which the codec reads as null, as before. No other type a stored journal holds
-- changes shape, so every game written in format 73 moves over.
WITH placer AS (SELECT encounter.game_bundle_id,
                       encounter.sequence,
                       (SELECT placed.entry -> 'fact' -> 'placedBy'
                        FROM journal_entry placed
                        WHERE placed.game_bundle_id = encounter.game_bundle_id
                          AND placed.sequence < encounter.sequence
                          AND placed.entry ->> 'kind' = 'FactRecorded'
                          AND placed.entry -> 'fact' ->> 'kind' = 'TraumaFact.TokenPlacedOnAlly'
                          AND placed.entry -> 'fact' ->> 'card' = encounter.entry -> 'fact' ->> 'card'
                        ORDER BY placed.sequence DESC
                        LIMIT 1) AS placed_by
                FROM journal_entry encounter
                WHERE encounter.entry ->> 'kind' = 'FactRecorded'
                  AND encounter.entry -> 'fact' ->> 'kind' = 'AllyFact.AllyEncountered'
                  AND encounter.game_bundle_id IN (SELECT id FROM game_bundle WHERE format_version = 73))
UPDATE journal_entry
SET entry = jsonb_set(journal_entry.entry, '{fact,placedBy}', placer.placed_by)
FROM placer
WHERE journal_entry.game_bundle_id = placer.game_bundle_id
  AND journal_entry.sequence = placer.sequence
  AND jsonb_typeof(placer.placed_by) = 'number';

UPDATE game_bundle
SET format_version = 74
WHERE format_version = 73;
