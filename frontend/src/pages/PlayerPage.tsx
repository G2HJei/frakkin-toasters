import { useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router';
import { AchievementsTab } from '../achievements/AchievementsTab';
import { useMe, useProfile, useStatistics, type Profile } from '../api/queries';
import { responseTime } from '../labels/clock';
import { ALL_GAMES, StatisticsFilters, StatisticsPanels } from '../statistics/Statistics';
import { isEmpty, summarize } from '../statistics/summary';
import { FinishedGameItem, OngoingGameItem } from './FinishedGames';
import { usePageTitle } from './pageTitle';

const TABS = [
  { tab: 'profile', name: 'Profile' },
  { tab: 'statistics', name: 'Statistics' },
  { tab: 'achievements', name: 'Achievements' },
] as const;

/** A user's page, which anyone logged in opens from his name. Its address names the tab, so that a link leads to it. */
export function PlayerPage() {
  const { id = '' } = useParams();
  const profile = useProfile(id);
  const me = useMe();
  usePageTitle(profile.data?.name ?? 'Player');
  const [params, setParams] = useSearchParams();
  const { tab, name } = TABS.find((one) => one.tab === params.get('tab')) ?? TABS[0];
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
            <div className="stats-stations" role="tablist">
              {TABS.map((one) => (
                <button
                  key={one.tab}
                  type="button"
                  role="tab"
                  className="link"
                  aria-selected={one.tab === tab}
                  onClick={() => setParams(one.tab === TABS[0].tab ? {} : { tab: one.tab }, { replace: true })}
                >
                  {one.name}
                </button>
              ))}
            </div>
            {tab === 'statistics' && statistics && <StatisticsFilters statistics={statistics} filters={filters} onChange={setFilters} />}
          </header>
          <div role="tabpanel" aria-label={name}>
            {tab === 'profile' && <ProfileTab profile={profile.data} mine={me.data?.id === id} />}
            {tab === 'statistics' &&
              (statistics ? <StatisticsPanels statistics={statistics} site={site.data} filters={filters} /> : <p className="muted">No finished games yet.</p>)}
            {tab === 'achievements' && <AchievementsTab standings={profile.data.achievements} mine={me.data?.id === id} />}
          </div>
        </>
      )}
    </main>
  );
}

function ProfileTab({ profile: { createdAt, averagePbemResponseSeconds: response, ongoing, games }, mine }: { profile: Profile; mine: boolean }) {
  return (
    <>
      <p className="player-facts">
        <span>{`Joined ${new Date(createdAt).toLocaleDateString()}`}</span>
        {response !== null && (
          <span title="How long a play-by-email game waits each time it comes to them, over the last 10 they completed">
            {`Average PBEM response time: ${responseTime(response * 1000)}`}
          </span>
        )}
        {mine && <Link to="/settings">Change your name</Link>}
      </p>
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
      {ongoing.length + games.length === 0 && <p className="muted">No games yet.</p>}
    </>
  );
}
