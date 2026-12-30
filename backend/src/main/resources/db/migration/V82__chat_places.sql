-- How many entries the journal of a running game had when the line was said: its place in the log of everyone at the
-- table, and in what the bots have seen. None outside a running game, for the lines of before, and for those an undo went
-- back past.
ALTER TABLE chat_message
    ADD COLUMN sequence integer;
