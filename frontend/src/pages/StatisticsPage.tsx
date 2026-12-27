import { useState } from 'react';
import { useStatistics } from '../api/queries';
import { ALL_GAMES, StatisticsFilters, StatisticsPanels } from '../statistics/Statistics';
import { isEmpty, summarize } from '../statistics/summary';
import { usePageTitle } from './pageTitle';

/** What everyone's finished games add up to, each game counted once at its table and once for every player in it. */
export function StatisticsPage() {
  usePageTitle('Statistics');
  const { data, isPending, error } = useStatistics();
  const [filters, setFilters] = useState(ALL_GAMES);
  const empty = !data || isEmpty(summarize(data, ALL_GAMES));
  return (
    <main className="page wide">
      <header className="page-head">
        <h1 className="label">Statistics</h1>
        <p className="flavor">
          Every finished game on Frakkin Toasters.
          {filters.perGame && ' Per game is what one player does in one.'}
        </p>
        {!empty && <StatisticsFilters statistics={data} filters={filters} onChange={setFilters} />}
      </header>
      {isPending && <p className="muted">Loading…</p>}
      {error && <p className="error">{error.message}</p>}
      {data && empty && <p className="muted">No finished games yet.</p>}
      {!empty && <StatisticsPanels statistics={data} site={data} ofSite filters={filters} />}
    </main>
  );
}
