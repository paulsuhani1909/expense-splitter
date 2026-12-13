import { Link } from 'react-router-dom';
import { useGroups } from '../api/hooks';
import { useAuth } from '../auth/AuthContext';
import { Avatar } from '../components/Avatar';

export function GroupsPage() {
  const { user, logout } = useAuth();
  const groups = useGroups(true);

  return (
    <>
      <header className="topbar">
        <h1>Your groups</h1>
        <Link to="/profile" className="link-button">
          {user?.name ?? 'Profile'}
        </Link>
      </header>
      <main className="page">
        {groups.isLoading && <p className="muted">Loading…</p>}
        {groups.isError && <p className="error-text">Could not load your groups.</p>}

        {groups.data && groups.data.length === 0 && (
          <div className="empty-state">
            <div className="big">🏠</div>
            <p className="lead">No groups yet</p>
            <p>Create one for your flat or trip and start splitting.</p>
          </div>
        )}

        {groups.data && groups.data.length > 0 && (
          <div className="card" style={{ padding: 0 }}>
            {groups.data.map((g) => (
              <Link
                key={g.id}
                to={`/groups/${g.id}`}
                className="list-item"
                style={{ padding: '14px 16px', color: 'inherit', textDecoration: 'none' }}
              >
                <div className="row-main">
                  <Avatar id={g.id} name={g.name} size={44} />
                  <div>
                    <div className="title">{g.name}</div>
                    <div className="muted">
                      {g.memberCount} member{g.memberCount === 1 ? '' : 's'} · {g.currency}
                    </div>
                  </div>
                </div>
                <span className="muted">›</span>
              </Link>
            ))}
          </div>
        )}

        <Link to="/groups/new" className="btn" style={{ marginTop: 12, textDecoration: 'none' }}>
          + New group
        </Link>

        <button className="link-button" style={{ marginTop: 20 }} onClick={logout}>
          Log out
        </button>
      </main>
    </>
  );
}
