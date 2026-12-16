-- Format 64 gives "Ragnar Anchorage" the Admiral's choice: RagnarAnchorageEvent names him and how many vipers and
-- raptors he repairs. A journal of format 63 holds the event without them, which reads as zeros, and a restore applies
-- its facts without running it again. Every journal of format 63 is one of format 64 too, so the games written in it
-- move over instead of being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 64
WHERE format_version = 63;
