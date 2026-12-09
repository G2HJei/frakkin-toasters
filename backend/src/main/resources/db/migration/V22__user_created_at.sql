-- When the user was created, which his page shows. The users from before have the time of this migration.
ALTER TABLE app_user
    ADD COLUMN created_at timestamptz NOT NULL DEFAULT now();
