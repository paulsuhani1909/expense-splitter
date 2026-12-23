import { render, screen, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { getTokens, setTokens } from '../api/tokenStore';
import { ProtectedRoute } from '../components/ProtectedRoute';
import { AuthProvider } from './AuthContext';

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

const user = { id: 1, name: 'Suhani', email: 's@example.com', upiId: null, emailReminders: true };

function renderApp() {
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter initialEntries={['/private']}>
        <AuthProvider>
          <Routes>
            <Route path="/login" element={<p>Login page</p>} />
            <Route
              path="/private"
              element={
                <ProtectedRoute>
                  <p>Private page</p>
                </ProtectedRoute>
              }
            />
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('restoring a session from the refresh cookie', () => {
  beforeEach(() => {
    setTokens(null);
    localStorage.clear();
  });
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('goes straight to login, without any request, when this browser never signed in', async () => {
    const fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);
    renderApp();
    expect(await screen.findByText('Login page')).toBeInTheDocument();
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('refreshes using the cookie and keeps the access token in memory only', async () => {
    localStorage.setItem('splitter.session', '1');
    const fetchMock = vi.fn(async (url: string, _init?: RequestInit) =>
      url.endsWith('/auth/refresh') ? json({ accessToken: 'new-access', expiresInSeconds: 900, user }) : json(user),
    );
    vi.stubGlobal('fetch', fetchMock);

    renderApp();
    expect(await screen.findByText('Private page')).toBeInTheDocument();

    const refreshCall = fetchMock.mock.calls.find(([u]) => String(u).endsWith('/auth/refresh'));
    expect(refreshCall).toBeDefined();
    const init = refreshCall![1] as RequestInit;
    expect((init.headers as Record<string, string>)['X-Requested-With']).toBe('splitter');
    expect(init.body).toBeUndefined(); // the token is in the cookie, not in the request

    expect(getTokens()?.accessToken).toBe('new-access');
    // Nothing secret is written to storage.
    expect(JSON.stringify({ ...localStorage })).not.toContain('new-access');
  });

  it('keeps the session when the server is only asleep', async () => {
    localStorage.setItem('splitter.session', '1');
    vi.stubGlobal('fetch', vi.fn(async () => new Response('<html>502</html>', { status: 502 })));
    renderApp();
    await waitFor(() => expect(screen.getByText('Login page')).toBeInTheDocument(), { timeout: 3000 });
    expect(localStorage.getItem('splitter.session')).toBe('1');
  });

  it('sends the person to login when the cookie is no longer valid', async () => {
    localStorage.setItem('splitter.session', '1');
    vi.stubGlobal('fetch', vi.fn(async () => json({ message: 'expired' }, 401)));
    renderApp();
    await waitFor(() => expect(screen.getByText('Login page')).toBeInTheDocument(), { timeout: 3000 });
    expect(localStorage.getItem('splitter.session')).toBeNull();
  });
});
