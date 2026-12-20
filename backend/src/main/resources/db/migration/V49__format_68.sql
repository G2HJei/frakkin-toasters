-- Format 68 adds the New Caprica Objective Card (ObjectiveCard.NEW_CAPRICA). No type a stored journal holds changes
-- shape, so every journal of format 67 is one of format 68 too, and the games written in it move over instead of being
-- abandoned at the deploy.
UPDATE game_bundle
SET format_version = 68
WHERE format_version = 67;
