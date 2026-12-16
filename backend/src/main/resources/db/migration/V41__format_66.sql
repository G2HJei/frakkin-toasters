-- Format 66 adds the 14th Motive Card, REMOVE_THE_THREAT, and the fact PlayerFact.AbilityLost, of a Gaius Baltar chosen
-- after the Sleeper Agent phase. A journal holds the Motive deck's order as it was shuffled, so a game of format 65 goes
-- on with its 13 cards. Every journal of format 65 is one of format 66 too, so the games
-- written in it move over instead of being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 66
WHERE format_version = 65;
