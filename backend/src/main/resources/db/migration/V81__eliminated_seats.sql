-- Whether the Ionian Nebula's Trial eliminated a seat's player, who has no character any more: his row keeps the last one
-- he played. Once: the games of before, whose rows left it out, by their journals.
ALTER TABLE seat_result
    ADD COLUMN eliminated boolean NOT NULL DEFAULT false;

INSERT INTO seat_result (game_bundle_id, player_number, character, eliminated)
SELECT DISTINCT ON (gone.game_bundle_id, gone.player_number) gone.game_bundle_id, gone.player_number, gone.character, true
FROM (SELECT game_bundle_id, sequence, CAST(entry -> 'fact' ->> 'playerNumber' AS integer) AS player_number
      FROM journal_entry
      WHERE entry -> 'fact' ->> 'kind' = 'PlayerFact.Eliminated') eliminated
         JOIN (SELECT game_bundle_id, sequence, CAST(entry -> 'fact' ->> 'playerNumber' AS integer) AS player_number,
                      entry -> 'fact' ->> 'character' AS character
               FROM journal_entry
               WHERE entry -> 'fact' ->> 'kind' = 'PlayerFact.CharacterRemoved') gone
              ON gone.game_bundle_id = eliminated.game_bundle_id
                  AND gone.player_number = eliminated.player_number
                  AND gone.sequence < eliminated.sequence
ORDER BY gone.game_bundle_id, gone.player_number, gone.sequence DESC
ON CONFLICT (game_bundle_id, player_number) DO UPDATE SET character  = excluded.character,
                                                          eliminated = true;
