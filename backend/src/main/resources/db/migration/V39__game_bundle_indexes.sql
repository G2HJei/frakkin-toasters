-- The games that aren't asked for by their id. The finished ones stay for good, so without these each such query reads
-- every game ever played. None holds updated_at, which the lists sort by: every move changes it, and an index on it
-- would make each move write all the table's indexes (no HOT update).

-- the games still to play: the play page asks for them every few seconds, and the sweeps of the bots and the
-- notifications for the running ones
CREATE INDEX game_bundle_live ON game_bundle (status) WHERE status <> 'FINISHED';

-- the site's last game played to its end (SiteHistory.lastGame), which the play page asks for with them
CREATE INDEX game_bundle_last_won ON game_bundle (ended_at DESC NULLS LAST, id)
    WHERE mode = 'STANDARD' AND status = 'FINISHED' AND end_reason = 'WON';

-- the game whose rematch a deleted one was: Cleanup and GameBundles.delete ask, and so does the foreign key
CREATE INDEX game_bundle_rematch ON game_bundle (rematch_id) WHERE rematch_id IS NOT NULL;
