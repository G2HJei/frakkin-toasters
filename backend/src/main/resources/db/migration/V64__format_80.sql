-- Format 80 only adds: the window before a die is rolled again (BeforeReroll), where a "Strategic Planning" may be
-- played. Every journal of format 79 is one of format 80 too, so the games written in it move over instead of being
-- abandoned at the deploy.
UPDATE game_bundle
SET format_version = 80
WHERE format_version = 79;
