-- A name is one user's, whatever its case ("Adama" is "adama"): a rename to another user's name is refused
-- (MeController), and a new user whose default name is taken gets a free one (Users). Once: every user whose name another
-- user has too goes, each of them, with every game he hosted, joined or held a seat of and everything of those games (as
-- GameBundles.delete deletes one), his rows in the games that stay, his logins and his sessions.
CREATE TEMPORARY TABLE doomed_user AS
SELECT id
FROM app_user
WHERE lower(name) IN (SELECT lower(name) FROM app_user GROUP BY lower(name) HAVING count(*) > 1);

CREATE TEMPORARY TABLE doomed_game AS
SELECT id FROM game_bundle WHERE host_user_id IN (SELECT id FROM doomed_user)
UNION
SELECT game_bundle_id FROM participant WHERE user_id IN (SELECT id FROM doomed_user)
UNION
SELECT game_bundle_id FROM seat_holder WHERE user_id IN (SELECT id FROM doomed_user);

-- a finished game whose rematch goes offers a new one
UPDATE game_bundle SET rematch_id = NULL WHERE rematch_id IN (SELECT id FROM doomed_game);
DELETE FROM journal_entry WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM participant WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM seat_holder WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM game_ban WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM vote WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM chat_message WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM problem_report WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM seat_result WHERE game_bundle_id IN (SELECT id FROM doomed_game);
DELETE FROM game_bundle WHERE id IN (SELECT id FROM doomed_game);

-- in the games that stay: a ban, a vote of a game he left, a line of a chat he no longer watches, a report
DELETE FROM game_ban WHERE user_id IN (SELECT id FROM doomed_user);
DELETE FROM vote WHERE user_id IN (SELECT id FROM doomed_user);
DELETE FROM chat_message WHERE user_id IN (SELECT id FROM doomed_user);
DELETE FROM problem_report WHERE user_id IN (SELECT id FROM doomed_user);

-- the principal's name of a session is the user's id (AppUserPrincipal); its attributes go with it
DELETE FROM spring_session WHERE principal_name IN (SELECT id::text FROM doomed_user);
DELETE FROM login_code WHERE user_id IN (SELECT id FROM doomed_user);
DELETE FROM user_identity WHERE user_id IN (SELECT id FROM doomed_user);
DELETE FROM app_user WHERE id IN (SELECT id FROM doomed_user);

DROP TABLE doomed_game;
DROP TABLE doomed_user;

CREATE UNIQUE INDEX app_user_name_key ON app_user (lower(name));
