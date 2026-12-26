-- Format 86 asks for the interrupt cards and the abilities of a window together again: a game that doesn't wait for
-- interrupt cards opens the window anew once the first of them has resolved (ReopenInterruptWindowEvent), in place of
-- asking for the abilities after the cards (OpenRollAbilityWindowEvent, CloseInterruptWindowEvent.abilitiesNext). The
-- events stand as a scope's own and inside what a scope queued, so they are rewritten wherever they are. A window that
-- asks for its cards as this runs asks for the abilities only if one is played.
UPDATE journal_entry
SET entry = replace(regexp_replace(entry::text, ', "abilitiesNext": (true|false)', '', 'g'),
                    '"OpenRollAbilityWindowEvent"', '"ReopenInterruptWindowEvent"')::jsonb
WHERE (entry::text LIKE '%"abilitiesNext"%' OR entry::text LIKE '%"OpenRollAbilityWindowEvent"%')
  AND game_bundle_id IN (SELECT id FROM game_bundle WHERE format_version = 85);

UPDATE game_bundle
SET format_version = 86
WHERE format_version = 85;
