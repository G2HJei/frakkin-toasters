-- Format 55 lets one answer play several interrupt cards: PlayInterruptCardEvent's card becomes the list cards. The
-- stored answers, where the event only ever stands as a scope's event, move their card into the list (a pass keeps
-- none), so the games written in format 54 move over instead of being abandoned at the deploy. The key's presence is
-- tested with ->, as the JDBC driver may take a ? for a parameter.
UPDATE journal_entry
SET entry = jsonb_set(entry, '{event}',
                      (entry -> 'event') - 'card'
                          || CASE
                                 WHEN jsonb_typeof(entry -> 'event' -> 'card') = 'object'
                                     THEN jsonb_build_object('cards', jsonb_build_array(entry -> 'event' -> 'card'))
                                 ELSE '{}'::jsonb
                          END)
WHERE entry ->> 'kind' = 'ScopeOpened'
  AND entry -> 'event' ->> 'kind' = 'PlayInterruptCardEvent'
  AND entry -> 'event' -> 'card' IS NOT NULL
  AND game_bundle_id IN (SELECT id FROM game_bundle WHERE format_version = 54);

UPDATE game_bundle
SET format_version = 55
WHERE format_version = 54;
