-- Format 81 only adds: Starbuck letting the Crisis Card a player with "Delusional Intuition" drew stand
-- (LetCrisisCardStandEvent). Every journal of format 80 is one of format 81 too, so the games written in it move over
-- instead of being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 81
WHERE format_version = 80;
