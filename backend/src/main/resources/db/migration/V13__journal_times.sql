-- When each entry was stored, for the times of the log's steps. The entries from before have none.
ALTER TABLE journal_entry
    ADD COLUMN recorded_at timestamptz;
