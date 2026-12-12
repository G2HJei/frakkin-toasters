-- A seat line of a running game's chat: its user, a person or a bot, took the seat or left it, and how. The page words
-- it: its text is empty.
ALTER TABLE chat_message
    ADD COLUMN seat_change text CHECK (seat_change IN ('TOOK', 'LEFT', 'VOTED_OUT', 'KICKED', 'BANNED', 'REMOVED'));
