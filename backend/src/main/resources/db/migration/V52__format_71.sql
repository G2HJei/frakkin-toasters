-- Format 71 adds the New Caprica board's actions: the occupation forces and the stacks with their facts and events, the
-- six locations' events, SkillCheckType.RESISTANCE_HQ and DETENTION, RollSource.OCCUPATION_FORCES_ATTACK and
-- DETAIN_HUMAN, the window after an attack on the occupation forces, and the turn's two facts of "Breeder's Canyon"'s
-- Cylon Action. No stored type changes, so every journal of format 70 is one of format 71 too, and the games written in it
-- move over instead of being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 71
WHERE format_version = 70;
