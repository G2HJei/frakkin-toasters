-- Format 70 adds the President's roll on New Caprica: its two events and RollSource.PRESIDENT_DETENTION. SendToBrigEvent
-- gains the prison it sends to, which a stored one lacks and reads as null, the "Brig" of a game off New Caprica, and
-- ExecuteEvent and FinishExecutionEvent each a flag that reads as false, an execution off New Caprica. Every journal of
-- format 69 is one of format 70 too, and the games written in it move over instead of being abandoned at the deploy.
UPDATE game_bundle
SET format_version = 70
WHERE format_version = 69;
