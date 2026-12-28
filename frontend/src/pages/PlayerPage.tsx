import { useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router';
import { AchievementsTab } from '../achievements/AchievementsTab';
import { useMe, useProfile, useStatistics, type Customization, type Profile } from '../api/queries';
import { useHoldReload } from '../live/newBuild';
import { CustomizePanel } from '../profile/CustomizePanel';
import { PersonnelFile, type Part } from '../profile/PersonnelFile';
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

  return (
    <main className="page wide player-page">
      <Link className="back-link" to="/users">
        ← Users
      </Link>
      {profile.isPending && <p className="muted">Loading…</p>}
      {profile.error && <p className="error">{profile.error.message}</p>}
      {profile.data && <Player key={id} profile={profile.data} mine={me.data?.id === id} />}
    </main>
  );
}

function Player({ profile, mine }: { profile: Profile; mine: boolean }) {
  const [params, setParams] = useSearchParams();
  const { tab, name } = TABS.find((one) => one.tab === params.get('tab')) ?? TABS[0];
  const [filters, setFilters] = useState(ALL_GAMES);
  const site = useStatistics();
  const statistics = isEmpty(summarize(profile.statistics, ALL_GAMES)) ? null : profile.statistics;
  // what he is choosing for his page, until he saves it or not
  const [draft, setDraft] = useState<Customization | null>(null);
  useHoldReload(draft !== null);
  const [asked, ask] = useState<{ part: Part; times: number }>({ part: 'portrait', times: 0 });
  const customize = (part: Part) => {
    setDraft(draft ?? profile.customization);
    ask({ part, times: asked.times + 1 });
  };

  return (
    <div className={`player ${tab}`}>
      {tab === 'profile' ? <PersonnelFile profile={profile} chosen={draft ?? profile.customization} onEdit={mine ? customize : undefined} /> : <h1 className="label">{profile.name}</h1>}
      <div className="player-head">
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
        {tab === 'profile' && mine && !draft && (
          <button type="button" onClick={() => customize('portrait')}>
            Customize
          </button>
        )}
        {tab === 'statistics' && statistics && <StatisticsFilters statistics={statistics} filters={filters} onChange={setFilters} />}
      </div>
      <div className="player-tab" role="tabpanel" aria-label={name}>
        {tab === 'profile' && draft && (
          <CustomizePanel profile={profile} chosen={draft} part={asked.part} asked={asked.times} onChange={setDraft} onPart={(part) => ask({ ...asked, part })} onClose={() => setDraft(null)} />
        )}
        {tab === 'profile' && <Games profile={profile} />}
        {tab === 'statistics' &&
          (statistics ? <StatisticsPanels statistics={statistics} site={site.data} filters={filters} /> : <p className="muted">No finished games yet.</p>)}
        {tab === 'achievements' && <AchievementsTab standings={profile.achievements} mine={mine} />}
      </div>
    </div>
  );
}

function Games({ profile: { ongoing, games } }: { profile: Profile }) {
  return (
    <>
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
