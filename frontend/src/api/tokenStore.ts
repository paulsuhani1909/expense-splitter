// The access token lives only in memory, so a script cannot read it back from storage.
// The long-lived refresh token is an httpOnly cookie the browser keeps and JavaScript cannot see.
// All we store is a harmless "signed in before" hint, so a visitor who never logged in does not trigger a refresh.

export interface Tokens {
  accessToken: string;
}

const HINT_KEY = 'splitter.session';
const OLD_TOKEN_KEY = 'splitter.tokens';

let tokens: Tokens | null = null;
const listeners = new Set<() => void>();

function removeOldStoredTokens() {
  try {
    // Earlier versions kept both tokens here; remove them so nothing sensitive is left behind.
    localStorage.removeItem(OLD_TOKEN_KEY);
  } catch {
    // Storage blocked: nothing to clean up.
  }
}
removeOldStoredTokens();

function writeHint(on: boolean) {
  try {
    if (on) localStorage.setItem(HINT_KEY, '1');
    else localStorage.removeItem(HINT_KEY);
  } catch {
    // Ignore: the person just has to log in again after closing the tab.
  }
}

/** True if this browser has signed in before, so a refresh cookie may exist. */
export function hasSessionHint(): boolean {
  try {
    return localStorage.getItem(HINT_KEY) === '1';
  } catch {
    return false;
  }
}

export function getTokens(): Tokens | null {
  return tokens;
}

export function setTokens(value: Tokens | null) {
  tokens = value;
  writeHint(value !== null);
  listeners.forEach((l) => l());
}

export function subscribeTokens(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}
