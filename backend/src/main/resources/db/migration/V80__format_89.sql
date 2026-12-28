-- Format 89 says where "Headstrong" makes a discard random (DiscardRandomSkillCardsEvent.headstrong, DiscardKind.HEADSTRONG),
-- which the games of before leave out. Those also hold no use of the abilities that act by themselves, so the turns
-- played before count none of them in the statistics.
UPDATE game_bundle
SET format_version = 89
WHERE format_version = 88;
