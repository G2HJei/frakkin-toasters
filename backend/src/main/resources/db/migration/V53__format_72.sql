-- Format 72 adds the New Caprica Crisis Cards: their 30 CrisisCard constants with their checks (SkillCheckType), the
-- set-aside deck (DeckId.NEW_CAPRICA_CRISIS), NewCapricaFact.CrisisDeckReplaced, their events and RollSources. No type a
-- stored journal holds changes shape, so a journal of format 71 is one of format 72 too, and the Kobol, Earth and Ionian
-- Nebula games written in it move over instead of being abandoned at the deploy. A New Caprica game of format 71 set no
-- New Caprica Crisis deck aside at its start, and its phase would begin with an empty Crisis deck: it stays at 71, and
-- the deploy abandons it.
UPDATE game_bundle
SET format_version = 72
WHERE format_version = 71
  AND objective <> 'NEW_CAPRICA';
