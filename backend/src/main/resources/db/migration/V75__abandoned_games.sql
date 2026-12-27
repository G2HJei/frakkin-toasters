-- An abandoned game is deleted from now on, so the old ones go too, with everything of theirs (as GameBundles.delete deletes
-- one), after V74 counted who left them. One a problem was reported from stays out of every list, as from now on: the report
-- needs its journal. A sandbox is its user's, and the cleanup deletes it.
CREATE TEMPORARY TABLE doomed_game AS
SELECT id
FROM game_bundle g
WHERE mode = 'STANDARD' AND end_reason = 'ABANDONED'
  AND NOT EXISTS (SELECT 1 FROM problem_report r WHERE r.game_bundle_id = g.id);

-- a finished game whose rematch goes offers a new one
UPDATE game_bundle SET rematch_id = NULL WHERE rematch_id IN (SELECT id FROM game_bundle WHERE end_reason = 'ABANDONED');
DELETE FROM journal_entry WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM participant WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM seat_holder WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM game_ban WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM vote WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM chat_message WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM seat_result WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM response_time WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM player_notes WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM game_bundle WHERE id IN (SELECT id FROM doomed_game);

DROP TABLE doomed_game;
