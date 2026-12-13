import { useState, type FormEvent } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { useCreateGroup } from '../api/hooks';
import { ErrorText } from '../components/ErrorText';

export function NewGroupPage() {
  const [name, setName] = useState('');
  const create = useCreateGroup();
  const navigate = useNavigate();

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    create.mutate(
      { name },
      { onSuccess: (group) => navigate(`/groups/${group.id}`, { replace: true }) },
    );
  }

  return (
    <>
      <header className="topbar">
        <Link to="/" className="link-button">
          ‹ Back
        </Link>
        <h1>New group</h1>
        <span style={{ width: 40 }} />
      </header>
      <main className="page">
        <form onSubmit={handleSubmit} className="card">
          <div className="field">
            <label htmlFor="name">Group name</label>
            <input
              id="name"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Flat 4B"
              required
              autoFocus
            />
          </div>
          <ErrorText error={create.error} />
          <button className="btn" type="submit" disabled={create.isPending}>
            {create.isPending ? 'Creating…' : 'Create group'}
          </button>
        </form>
        <p className="muted">You'll be the admin. Add roommates by email once it's created.</p>
      </main>
    </>
  );
}
