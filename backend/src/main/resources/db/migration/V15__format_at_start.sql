-- A game is locked to the journal format of its first entries, which its start writes: a lobby has no journal, so it has
-- no format either, and a deploy that raises the format leaves it alone. The games that never left their lobby, a
-- cancelled one too, drop the format they were created with.
ALTER TABLE game_bundle
    ALTER COLUMN format_version DROP NOT NULL;

UPDATE game_bundle
SET format_version = NULL
WHERE started_at IS NULL;
