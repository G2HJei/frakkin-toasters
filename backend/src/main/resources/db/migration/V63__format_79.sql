-- Format 79 says how many characters each player bans before they choose (GameOptions.bansPerPlayer, 5 at most), where
-- format 78 said only that they do (playersBanCharacters), until there were as many characters left as players. That
-- never took more than 8 each, so a started game with 8 goes on as it began. A lobby, and a rematch, takes the most there
-- is now, and its resources the new limit of 3 more or 3 less.
UPDATE journal_entry
SET entry = jsonb_set(entry #- '{fact,options,playersBanCharacters}', '{fact,options,bansPerPlayer}', '8')
WHERE entry ->> 'kind' = 'FactRecorded'
  AND entry -> 'fact' ->> 'kind' = 'GameFact.GameStarted'
  AND entry #> '{fact,options,playersBanCharacters}' = 'true'
  AND game_bundle_id IN (SELECT id FROM game_bundle WHERE format_version = 78);

UPDATE game_bundle
SET options = (options - 'playersBanCharacters') || '{"bansPerPlayer": 5}'
WHERE options -> 'playersBanCharacters' = 'true';

UPDATE game_bundle
SET options = jsonb_set(options, '{resources}',
                        (SELECT jsonb_object_agg(key, greatest(-3, least(3, value::int)))
                         FROM jsonb_each_text(options -> 'resources')))
WHERE options -> 'resources' <> '{}';

UPDATE game_bundle
SET format_version = 79
WHERE format_version = 78;
