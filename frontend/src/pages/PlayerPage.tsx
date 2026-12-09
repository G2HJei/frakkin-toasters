import { Link, useParams } from 'react-router';
import { useMe, useProfile } from '../api/queries';
import { FinishedGameItem, OngoingGameItem } from './FinishedGames';

/**
 * A user's page, which anyone logged in opens from his name: when he joined, the games he plays, then the finished ones
 * he played, the last ones first.
 */
export function PlayerPage() {
  const { id = '' } = useParams();
  const profile = useProfile(id);
  const me = useMe();
  const mine = me.data?.id === id;
  const ongoing = profile.data?.ongoing ?? [];
  const games = profile.data?.games ?? [];
  const won = games.filter((game) => game.heldToTheEnd && game.won).length;

  return (
    <main className="page wide player-page">
      <Link className="back-link" to="/users">
        ← Users
      </Link>
      {profile.isPending && <p className="muted">Loading…</p>}
      {profile.error && <p className="error">{profile.error.message}</p>}
      {profile.data && (
        <>
          <header className="page-head">
            <h1 className="label">{profile.data.name}</h1>
            <p className="flavour">
              {`Joined ${new Date(profile.data.createdAt).toLocaleDateString()} · `}
              {games.length === 0 ? 'No finished game yet.' : `${games.length} finished ${games.length === 1 ? 'game' : 'games'}, ${won} won.`}
              {mine && (
                <>
                  {' '}
                  <Link to="/settings">Change your name</Link>
                </>
              )}
            </p>
          </header>
          {ongoing.length > 0 && (
            <section className="panel cf" aria-label="Ongoing games">
              <div className="panel-head">
                <h2>Ongoing games</h2>
              </div>
              <ul className="games finished-games">
                {ongoing.map((game) => (
                  <OngoingGameItem key={game.id} game={game} />
                ))}
              </ul>
            </section>
          )}
          {games.length > 0 && (
            <section className="panel cf" aria-label="Finished games">
              <div className="panel-head">
                <h2>Finished games</h2>
              </div>
              <ul className="games finished-games">
                {games.map((game) => (
                  <FinishedGameItem key={game.id} game={game} />
                ))}
              </ul>
            </section>
          )}
        </>
      )}
    </main>
  );
}
