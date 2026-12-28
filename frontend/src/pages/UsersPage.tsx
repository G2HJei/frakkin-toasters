import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { AchievementTile } from '../achievements/AchievementTile';
import { useMe, useUsers, type UserListPage } from '../api/queries';
import { rankPinArt } from '../art/images';
import { achievementName, RANKS } from '../labels/achievements';
import { achievementTip } from '../labels/profile';
import { Photo } from '../profile/Photo';
import { Tips } from '../statistics/Tips';
import { usePageTitle } from './pageTitle';

const TYPING_MILLIS = 250;
const MAX_NAME = 40;

// the first page and an empty search are left out
function address(search: string, page = 1): Record<string, string> {
  return { ...(search && { search }), ...(page > 1 && { page: String(page) }) };
}

function countLine({ total, search }: UserListPage): string {
  const survivors = `${total} ${total === 1 ? 'survivor' : 'survivors'}`;
  if (!search) {
    return `${survivors} in search of a home.`;
  }
  return total === 0 ? 'No survivor goes by that name.' : `${survivors} found.`;
}

/** Everyone, or whom the search finds. The address names the search and the page, so that a way back leads to them. */
export function UsersPage() {
  usePageTitle('Users');
  const [params, setParams] = useSearchParams();
  const search = params.get('search') ?? '';
  const asked = Number(params.get('page'));
  const users = useUsers(search.trim(), Number.isInteger(asked) && asked > 0 ? asked : 1);
  const me = useMe();
  const { users: list, page, pages } = users.data ?? { users: [], page: 1, pages: 1 };

  // what he types, until the address has it
  const [typed, setTyped] = useState<string | null>(null);
  if (typed === search) {
    setTyped(null);
  }
  useEffect(() => {
    if (typed === null) {
      return;
    }
    const timer = window.setTimeout(() => setParams(address(typed), { replace: true }), TYPING_MILLIS);
    return () => window.clearTimeout(timer);
  }, [typed, setParams]);

  return (
    <main className="page wide">
      <header className="page-head">
        <h1 className="label">Users</h1>
        {users.data && (
          <p className="flavor" role="status">
            {countLine(users.data)}
          </p>
        )}
        <input
          type="search"
          className="user-search"
          value={typed ?? search}
          maxLength={MAX_NAME}
          placeholder="Search by name"
          aria-label="Search by name"
          onChange={(event) => setTyped(event.target.value)}
        />
      </header>
      {users.isPending && <p className="muted">Loading…</p>}
      {users.error && <p className="error">{users.error.message}</p>}
      <Tips>
        <ul className="user-list" aria-label="users">
          {list.map(({ id, name, rank, portrait, achievements }) => (
            <li key={id} className="user-file">
              <Photo name={name} portrait={portrait} />
              <div>
                <Link className="user-name" to={`/users/${id}`}>
                  {name}
                </Link>
                {id === me.data?.id && <span className="badge">you</span>}
                <p className="user-rank">
                  {rank > 0 && <img src={rankPinArt(RANKS[rank - 1]).url} alt="" />}
                  {RANKS[rank - 1] ?? 'No rank yet'}
                </p>
                {achievements.length > 0 && (
                  <ul className="user-medals" aria-label={`${name}'s achievements`}>
                    {achievements.map(({ achievement, tier }) => (
                      <li key={achievement} data-tip={achievementTip(achievement, tier)} aria-label={achievementName(achievement)}>
                        <AchievementTile achievement={achievement} tier={tier} />
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            </li>
          ))}
        </ul>
      </Tips>
      {pages > 1 && (
        <nav className="pager" aria-label="pages">
          <PageLink search={search} page={page - 1} pages={pages} name="Previous" />
          <span>{`Page ${page} of ${pages}`}</span>
          <PageLink search={search} page={page + 1} pages={pages} name="Next" />
        </nav>
      )}
    </main>
  );
}

function PageLink({ search, page, pages, name }: { search: string; page: number; pages: number; name: string }) {
  if (page < 1 || page > pages) {
    return (
      <button type="button" disabled>
        {name}
      </button>
    );
  }
  return (
    <Link className="button" to={{ search: new URLSearchParams(address(search, page)).toString() }}>
      {name}
    </Link>
  );
}
