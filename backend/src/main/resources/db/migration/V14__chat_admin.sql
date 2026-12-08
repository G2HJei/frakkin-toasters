-- An admin line of a game's chat is the site's own, which no user wrote: the warning that a lobby is deleted soon.
ALTER TABLE chat_message
    ALTER COLUMN user_id DROP NOT NULL;
