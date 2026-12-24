-- Format 82 only adds: the draws that several players pick at once (OweDrawEvent, PickDrawEvent, DrawPickedCardsEvent
-- and their facts GameFact.DrawOwed, DrawPicked, DrawResolved and DrawsSettled) and the draw limit MAY_DRAW_2. Every
-- journal of format 81 is one of format 82 too, so the games written in it move over instead of being abandoned at the
-- deploy: a draw they already asked for one player at a time is still answered so.
UPDATE game_bundle
SET format_version = 82
WHERE format_version = 81;
