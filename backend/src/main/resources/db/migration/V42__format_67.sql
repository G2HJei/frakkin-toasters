-- Format 67 adds OfferTraumaDiscardEvent, "Strange Music"'s discard offered after its look. A journal holds the events
-- as they were queued, so every journal of format 66 is one of format 67 too, and the games written in it move over
-- instead of being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 67
WHERE format_version = 66;
