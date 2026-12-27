import { useState } from 'react';
import { Link, useParams } from 'react-router';
import { useMe, useProfile, useStatistics } from '../api/queries';
import { responseTime } from '../labels/clock';
import { ALL_GAMES, StatisticsFilters, StatisticsPanels } from '../statistics/Statistics';
import { isEmpty, summarize } from '../statistics/summary';
import { FinishedGameItem, OngoingGameItem } from './FinishedGames';
import { usePageTitle } from './pageTitle';

/**
 * A user's page, which anyone logged in opens from his name: when he joined, his statistics, the games he plays, then the
 * finished ones he played, the last ones first.
 */
export function PlayerPage() {
  const { id = '' } = useParams();
  const profile = useProfile(id);
  usePageTitle(profile.data?.name ?? 'Player');
  const me = useMe();
  const mine = me.data?.id === id;
  const ongoing = profile.data?.ongoing ?? [];
  const games = profile.data?.games ?? [];
  const response = profile.data?.averagePbemResponseSeconds ?? null;
  const [filters, setFilters] = useState(ALL_GAMES);
  const site = useStatistics();
  const statistics = profile.data && !isEmpty(summarize(profile.data.statistics, ALL_GAMES)) ? profile.data.statistics : null;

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
            <p className="flavor">
              {`Joined ${new Date(profile.data.createdAt).toLocaleDateString()}`}
              {!statistics && ' · No finished games yet.'}
              {mine && (
                <>
                  {' '}
                  <Link to="/settings">Change your name</Link>
                </>
              )}
              {response !== null && (
                <span className="response-time" title="How long a play-by-email game waits each time it comes to them, over the last 10 they completed">
                  {`Average PBEM response time: ${responseTime(response * 1000)}`}
                </span>
              )}
            </p>
            {statistics && <StatisticsFilters statistics={statistics} filters={filters} onChange={setFilters} />}
          </header>
          {statistics && <StatisticsPanels statistics={statistics} site={site.data} filters={filters} />}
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
