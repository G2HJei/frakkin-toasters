-- A user's auto-pass defaults ask or pass for good: the settings offered "Pass once" too, which each game he joined
-- then passed one time. Those toggles ask now, as PUT /api/me/auto-pass refuses them from here on. The participants'
-- rows keep theirs: a "Pass once" is a game's.
UPDATE app_user
SET auto_pass = auto_pass - ARRAY(SELECT key FROM jsonb_each_text(auto_pass) WHERE value = 'PASS_ONCE')
WHERE jsonb_path_exists(auto_pass, '$.* ? (@ == "PASS_ONCE")');
