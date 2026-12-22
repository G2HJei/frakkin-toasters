-- The host picks in the lobby how the game's rules change (GameOptions): characters nobody may play, bans by the
-- players, starting resources, and so on. An option at its default is left out, so {} is a game by the lobby's defaults.
ALTER TABLE game_bundle
    ADD COLUMN options jsonb NOT NULL DEFAULT '{}';

-- Format 77 journals the options in GameStarted. The games written in format 76 all had the Personal Goals and the Final
-- Five among their Loyalty Cards, which are options now, so theirs say so: a rematch deals them too. An open lobby gets
-- the defaults, as a new one.
UPDATE journal_entry
SET entry = jsonb_set(entry, '{fact,options}', '{"personalGoals": true, "finalFive": true}')
WHERE entry ->> 'kind' = 'FactRecorded'
  AND entry -> 'fact' ->> 'kind' = 'GameFact.GameStarted'
  AND game_bundle_id IN (SELECT id FROM game_bundle WHERE format_version = 76);

UPDATE game_bundle
SET options = '{"personalGoals": true, "finalFive": true}'
WHERE status <> 'LOBBY';

UPDATE game_bundle
SET format_version = 77
WHERE format_version = 76;
