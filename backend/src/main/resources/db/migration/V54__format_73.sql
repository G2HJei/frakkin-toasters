-- Format 73 adds the end of the New Caprica phase: Galactica's return and the Admiral's order to leave
-- (NewCapricaFact.GalacticaReturned and GalacticaLeft), their events and the sandbox's BringGalacticaBackEvent, and an
-- ExecuteEvent of a player left behind on New Caprica (leftBehind), which a stored journal leaves out as false. No type a
-- stored journal holds changes shape otherwise, so a journal of format 72 is one of format 73 too, and every game written
-- in it moves over, a New Caprica one too: it plays on under the new rules, and Galactica returns at its next "Auto Jump".
UPDATE game_bundle
SET format_version = 73
WHERE format_version = 72;
