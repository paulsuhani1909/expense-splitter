import { useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useUpdateProfile } from '../api/hooks';
import { useAuth } from '../auth/AuthContext';
import { ErrorText } from '../components/ErrorText';

export function ProfilePage() {
  const { user, logout, logoutEverywhere } = useAuth();
  const [logoutError, setLogoutError] = useState<string | null>(null);
  const update = useUpdateProfile();
  const [upiId, setUpiId] = useState('');

  useEffect(() => {
    if (user?.upiId) setUpiId(user.upiId);
  }, [user?.upiId]);

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    update.mutate({ upiId });
  }

  return (
    <>
      <header className="topbar">
        <Link to="/" className="link-button">
          ‹ Back
        </Link>
        <h1>Profile</h1>
        <span style={{ width: 40 }} />
      </header>
      <main className="page">
        <div className="card">
          <div className="field">
            <label>Name</label>
            <div>{user?.name}</div>
          </div>
          <div className="field">
            <label>Email</label>
            <div>{user?.email}</div>
          </div>
        </div>

        <form onSubmit={handleSubmit} className="card">
          <div className="field">
            <label htmlFor="upiId">UPI ID</label>
            <input
              id="upiId"
              placeholder="you@okbank"
              value={upiId}
              onChange={(e) => setUpiId(e.target.value)}
            />
            <p className="muted">Lets roommates pay you back with one tap.</p>
          </div>
          {update.isSuccess && <p className="muted">Saved.</p>}
          <ErrorText error={update.error} />
          <button className="btn" type="submit" disabled={update.isPending}>
            {update.isPending ? 'Saving…' : 'Save'}
          </button>
        </form>

        <div className="card">
          <label className="checkbox-row" htmlFor="emailReminders">
            <input
              id="emailReminders"
              type="checkbox"
              checked={user?.emailReminders ?? true}
              disabled={update.isPending}
              onChange={(e) => update.mutate({ emailReminders: e.target.checked })}
            />
            <span style={{ flex: 1 }}>
              Email me weekly reminders and monthly summaries
              <span className="muted" style={{ display: 'block' }}>
                A weekly note when you owe someone, and a summary at the start of each month.
              </span>
            </span>
          </label>
        </div>

        <button className="link-button" onClick={logout}>
          Log out
        </button>
        <button
          className="link-button"
          style={{ marginLeft: 16 }}
          onClick={() => {
            setLogoutError(null);
            logoutEverywhere().catch(() => setLogoutError('Could not log out everywhere. Try again.'));
          }}
        >
          Log out on all devices
        </button>
        {logoutError && <p className="error-text">{logoutError}</p>}
      </main>
    </>
  );
}
