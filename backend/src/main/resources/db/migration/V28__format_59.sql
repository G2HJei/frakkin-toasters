-- Format 59 only adds types: the allies of the Ionian Nebula, their facts and events, the effects of their results,
-- an ally roll per die-rolling ally, and the vipers in space nobody pilots as an area to damage. No journal of format
-- 58 names any of them, so every one is a journal of format 59 too, and the games written in it move over instead of
-- being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 59
WHERE format_version = 58;
