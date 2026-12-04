-- When the game left its lobby and when it ended, for the table's game clock. An undo that takes back the ending clears
-- ended_at. The games from before have only their lobby's creation and their last change: those stand in for them. A
-- cancelled game never left its lobby.
ALTER TABLE game_bundle
    ADD COLUMN started_at timestamptz,
    ADD COLUMN ended_at   timestamptz;

UPDATE game_bundle
SET started_at = created_at
WHERE status <> 'LOBBY'
  AND end_reason IS DISTINCT FROM 'CANCELLED';

UPDATE game_bundle
SET ended_at = updated_at
WHERE status = 'FINISHED';
