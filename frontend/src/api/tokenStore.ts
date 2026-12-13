export interface Tokens {
  accessToken: string;
  refreshToken: string;
}

const STORAGE_KEY = 'splitter.tokens';

let tokens: Tokens | null = load();
const listeners = new Set<() => void>();

function load(): Tokens | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    return raw ? (JSON.parse(raw) as Tokens) : null;
  } catch {
    // Private browsing / blocked storage: fall back to no persisted session.
    return null;
  }
}

function persist(value: Tokens | null) {
  try {
    if (value) localStorage.setItem(STORAGE_KEY, JSON.stringify(value));
    else localStorage.removeItem(STORAGE_KEY);
  } catch {
    // Ignore: the session just won't survive a refresh in this browser.
  }
}

export function getTokens(): Tokens | null {
  return tokens;
}

export function setTokens(value: Tokens | null) {
  tokens = value;
  persist(value);
  listeners.forEach((l) => l());
}

export function subscribeTokens(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}
