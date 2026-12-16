-- What tells a user that a game waits for him, or that its chat goes on (NotificationSettings): the sound in the game's
-- tab, a push to the app on his phone, and an email. The users of before get the defaults of a new one.
ALTER TABLE app_user
    ADD COLUMN notifications jsonb NOT NULL DEFAULT '{"sound": true, "push": false, "email": true}';

-- The seat's player was told by a push or an email that the game waits for him, and took no move since: he is told once
-- (MoveNotices). Stored, so a deploy tells nobody twice.
ALTER TABLE participant
    ADD COLUMN notified_to_move boolean NOT NULL DEFAULT false;

-- A row for each installed app that receives its user's pushes: where its browser's push service takes them, and the
-- app's keys to encrypt them with (RFC 8291).
CREATE TABLE push_subscription
(
    endpoint   text PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES app_user (id),
    p256dh     text        NOT NULL,
    auth       text        NOT NULL,
    created_at timestamptz NOT NULL
);

CREATE INDEX push_subscription_user ON push_subscription (user_id);
