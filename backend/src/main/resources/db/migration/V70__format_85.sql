-- Format 85 lets the character abilities on a die roll be used whatever interrupt cards were played: a game that doesn't
-- wait for interrupt cards asks for them after the cards (OpenRollAbilityWindowEvent,
-- CloseInterruptWindowEvent.abilitiesNext). The running games, which V69 left waiting, stop waiting from here on, as a
-- new game does. A finished one keeps what it was played with.
UPDATE journal_entry
SET entry = entry #- '{fact,options,waitForInterrupts}'
WHERE entry ->> 'kind' = 'FactRecorded'
  AND entry -> 'fact' ->> 'kind' = 'GameFact.GameStarted'
  AND game_bundle_id IN (SELECT id FROM game_bundle WHERE status = 'RUNNING' AND format_version = 84);

UPDATE game_bundle
SET options = options - 'waitForInterrupts'
WHERE status = 'RUNNING';

UPDATE game_bundle
SET format_version = 85
WHERE format_version = 84;
