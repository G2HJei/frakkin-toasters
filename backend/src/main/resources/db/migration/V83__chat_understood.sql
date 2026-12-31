-- Whether the bots at the table took the line for one they know, as it was said: whom it names may have left the game
-- since. A bot says no other lines; what people said before isn't marked.
ALTER TABLE chat_message
    ADD COLUMN understood boolean NOT NULL DEFAULT false;
UPDATE chat_message SET understood = true
WHERE seat_change IS NULL AND user_id IN (SELECT id FROM app_user WHERE bot IS NOT NULL);
