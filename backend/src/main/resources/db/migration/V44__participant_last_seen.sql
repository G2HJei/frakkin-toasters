-- When the user last had the game open: what its chat said since then is new to him. The participants from before have
-- the time of this migration, so nothing turns new at once.
ALTER TABLE participant
    ADD COLUMN last_seen_at timestamptz NOT NULL DEFAULT now();
