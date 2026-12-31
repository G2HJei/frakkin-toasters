-- Format 90 says only whether the host of a practice game starts as a Cylon, who is player 1 (GameOptions.startAsCylon),
-- where format 88 named a player of any seat (startingCylon, picked in participant.starting_cylon). Another player's pick
-- is dropped: a game that dealt its Loyalty Cards keeps them as they are. The lobby's options hold the choice now, and a
-- rematch takes them over.
UPDATE journal_entry
SET entry = CASE WHEN entry #> '{fact,options,startingCylon}' = '1'
                 THEN jsonb_set(entry, '{fact,options,startAsCylon}', 'true')
                 ELSE entry END #- '{fact,options,startingCylon}'
WHERE entry ->> 'kind' = 'FactRecorded'
  AND entry -> 'fact' ->> 'kind' = 'GameFact.GameStarted'
  AND entry #> '{fact,options,startingCylon}' IS NOT NULL
  AND game_bundle_id IN (SELECT id FROM game_bundle WHERE format_version = 89);

UPDATE game_bundle g
SET options = g.options || '{"startAsCylon": true}'
FROM participant p
WHERE p.game_bundle_id = g.id AND p.user_id = g.host_user_id AND p.player_number = 1 AND p.starting_cylon;

ALTER TABLE participant
    DROP COLUMN starting_cylon;

UPDATE game_bundle
SET format_version = 90
WHERE format_version = 89;
