import { Link } from 'react-router';
import { AchievementTile } from '../achievements/AchievementTile';
import { useMe, useUsers } from '../api/queries';
import { militaryPinArt } from '../art/images';
import { achievementName, RANKS } from '../labels/achievements';
import { achievementTip } from '../labels/profile';
import { Photo } from '../profile/Photo';
import { Tips } from '../statistics/Tips';
import { usePageTitle } from './pageTitle';

export function UsersPage() {
  usePageTitle('Users');
  const users = useUsers();
  const me = useMe();
  const list = users.data ?? [];

  return (
    <main className="page wide">
      <header className="page-head">
        <h1 className="label">Users</h1>
        {users.data && <p className="flavor">{`${list.length} survivors in search of a home.`}</p>}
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
                  {rank > 0 && <img src={militaryPinArt(RANKS[rank - 1])?.url} alt="" loading="lazy" />}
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
    </main>
  );
}
