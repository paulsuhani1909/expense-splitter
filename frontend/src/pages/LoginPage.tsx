import { useState, type FormEvent } from 'react';
import { Navigate } from 'react-router-dom';
import { useLogin, useSignup } from '../api/hooks';
import { useAuth } from '../auth/AuthContext';
import { ErrorText } from '../components/ErrorText';

export function LoginPage() {
  const { isAuthenticated } = useAuth();
  const [mode, setMode] = useState<'login' | 'signup'>('login');
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');

  const login = useLogin();
  const signup = useSignup();
  const pending = login.isPending || signup.isPending;
  const error = login.error ?? signup.error;

  if (isAuthenticated) return <Navigate to="/" replace />;

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (mode === 'login') {
      login.mutate({ email, password });
    } else {
      signup.mutate({ name, email, password });
    }
  }

  return (
    <div>
      <div className="login-hero">
        <div className="login-emoji" aria-hidden="true">🍕 🛒 💡</div>
        <h1 className="brand">Splitter</h1>
        <p>Split bills with your roommates, settle up with UPI.</p>
      </div>

      <div className="login-card">
      <div className="auth-tabs">
        <button
          type="button"
          className={`auth-tab ${mode === 'login' ? 'active' : ''}`}
          onClick={() => setMode('login')}
        >
          Log in
        </button>
        <button
          type="button"
          className={`auth-tab ${mode === 'signup' ? 'active' : ''}`}
          onClick={() => setMode('signup')}
        >
          Sign up
        </button>
      </div>

      <form onSubmit={handleSubmit} className="card">
        {mode === 'signup' && (
          <div className="field">
            <label htmlFor="name">Name</label>
            <input id="name" value={name} onChange={(e) => setName(e.target.value)} required />
          </div>
        )}
        <div className="field">
          <label htmlFor="email">Email</label>
          <input
            id="email"
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            required
          />
        </div>
        <div className="field">
          <label htmlFor="password">Password</label>
          <input
            id="password"
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            minLength={8}
            required
          />
          {mode === 'signup' && <p className="muted">At least 8 characters.</p>}
        </div>
        <ErrorText error={error} />
        <button className="btn" type="submit" disabled={pending}>
          {pending ? 'Please wait…' : mode === 'login' ? 'Log in' : 'Create account'}
        </button>
      </form>
      </div>
    </div>
  );
}
