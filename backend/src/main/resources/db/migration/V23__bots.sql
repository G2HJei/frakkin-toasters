-- A bot is a user the server plays: bot names its preset (core's BotPreset), null for a person. Six of each preset, so
-- a table of one person and six bots seats six of one kind. A bot has no identity and no email: nobody logs in as one.
ALTER TABLE app_user
    ADD COLUMN bot text CHECK (bot IN ('STEADY', 'BOLD', 'WARY', 'ROOKIE'));

CREATE TEMPORARY TABLE bot_name AS
SELECT preset.bot, preset.label || ' Bot ' || n AS name
FROM (VALUES ('STEADY', 'Steady'), ('BOLD', 'Bold'), ('WARY', 'Wary'), ('ROOKIE', 'Rookie')) AS preset (bot, label),
     generate_series(1, 6) AS n;

-- A person who holds a bot's name, whatever its case, gets a free one first, as a new user whose default name is taken
-- does (Users.freeName): the name with " 2", " 3" and so on, cut to fit 40 characters.
DO
$$
    DECLARE
        person    record;
        n         integer;
        candidate text;
    BEGIN
        FOR person IN SELECT id, name FROM app_user WHERE lower(name) IN (SELECT lower(name) FROM bot_name)
            LOOP
                n := 2;
                LOOP
                    candidate := left(person.name, 40 - length(' ' || n)) || ' ' || n;
                    EXIT WHEN NOT EXISTS (SELECT 1 FROM app_user WHERE lower(name) = lower(candidate));
                    n := n + 1;
                END LOOP;
                UPDATE app_user SET name = candidate WHERE id = person.id;
            END LOOP;
    END
$$;

-- No auto-pass toggles: a bot answers every decision itself.
INSERT INTO app_user (id, name, bot)
SELECT gen_random_uuid(), name, bot
FROM bot_name;

DROP TABLE bot_name;

-- The host took a bot out of its seat.
ALTER TABLE seat_holder
    DROP CONSTRAINT seat_holder_reason_check;
ALTER TABLE seat_holder
    ADD CONSTRAINT seat_holder_reason_check CHECK (reason IN ('LEFT', 'VOTED_OUT', 'KICKED', 'BANNED', 'REMOVED'));
