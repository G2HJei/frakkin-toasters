-- Once: the seats of the games that were running before seat_result, so that each seat of every game has its row. Their
-- characters are written as they change only from V11 on, and these games are of an older format, which the deploy
-- abandons, so their rows have no character, nor who won or was a Cylon. A seat left vacant gets its row too.
INSERT INTO seat_result (game_bundle_id, player_number)
SELECT g.id, seat
FROM game_bundle g
         CROSS JOIN LATERAL generate_series(1, g.player_count) AS seat
WHERE g.mode = 'STANDARD'
  AND g.status = 'FINISHED'
ON CONFLICT DO NOTHING;
