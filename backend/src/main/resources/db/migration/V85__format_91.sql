-- Format 91 has the players ban their characters all at once and in secret, and reveals the bans together (OpenBansEvent,
-- RevealBansEvent, GameFact.BanPicked and BanDropped), where format 90 had them ban in turn, each ban asking for the next.
-- A game in the middle of its bans goes on with the ones made so far: the ban it waits for is taken out of what the last
-- scope that asked for one queued, so the first player chooses his character next. Every other journal stays as it is.
WITH bans AS (SELECT game_bundle_id,
                     max(sequence) FILTER (WHERE entry ->> 'kind' = 'ScopeClosed') AS asked,
                     max(sequence) FILTER (WHERE entry ->> 'kind' = 'ScopeOpened') AS banned
              FROM journal_entry
              WHERE entry::text LIKE '%"BanCharacterEvent"%'
                AND game_bundle_id IN (SELECT id FROM game_bundle WHERE format_version = 90)
              GROUP BY game_bundle_id),
     ended AS (UPDATE journal_entry e
         SET entry = regexp_replace(e.entry::text,
                                    '\{"kind": "Single", "event": \{[^{}]*"BanCharacterEvent"[^{}]*\}\}',
                                    '{"kind": "None"}')::jsonb
         FROM bans
         WHERE e.game_bundle_id = bans.game_bundle_id
             AND e.sequence = bans.asked
             AND (bans.banned IS NULL OR bans.asked > bans.banned)
         RETURNING e.game_bundle_id),
     first_player AS (SELECT game_bundle_id, (entry #>> '{fact,playerNumber}')::int AS number
                      FROM journal_entry
                      WHERE game_bundle_id IN (SELECT game_bundle_id FROM ended)
                        AND entry -> 'fact' ->> 'kind' = 'GameFact.CurrentPlayerChanged'),
     notified AS (UPDATE participant p
         SET notified_to_move = false
         FROM first_player f
         WHERE p.game_bundle_id = f.game_bundle_id
             AND p.player_number <> f.number)
UPDATE game_bundle g
SET waiting_for_player_numbers = ARRAY [f.number]
FROM first_player f
WHERE g.id = f.game_bundle_id;

UPDATE game_bundle
SET format_version = 91
WHERE format_version = 90;
