import { getTokens, setTokens } from './tokenStore';
import type { ApiErrorBody, AuthResponse } from './types';

const BASE_URL: string = import.meta.env.VITE_API_BASE_URL ?? '/api/v1';

// Sent on the cookie endpoints. A page on another site cannot add this header to a form post.
const COOKIE_ENDPOINT_HEADERS = { 'Content-Type': 'application/json', 'X-Requested-With': 'splitter' };

/** Tells the server to end this session and clear the cookie. Best effort: the person is logged out here either way. */
export async function endSessionOnServer(): Promise<void> {
  try {
    await fetch(`${BASE_URL}/auth/logout`, {
      method: 'POST',
      headers: COOKIE_ENDPOINT_HEADERS,
      credentials: 'same-origin',
    });
  } catch {
    // Offline or the server is asleep: nothing more to do.
  }
}

export const WAKING_MESSAGE =
  'The server is waking up after a quiet spell. This can take up to 3 minutes. Please wait a little and try again.';

export class ApiError extends Error {
  status: number;
  code: string;
  fieldErrors?: Record<string, string>;

  constructor(body: ApiErrorBody) {
    super(body.message);
    this.status = body.status;
    this.code = body.code;
    this.fieldErrors = body.fieldErrors;
  }
}

// Only one refresh should ever be in flight -- if several requests 401 at the same moment, they all
// wait on this same promise instead of each firing their own refresh call.
let refreshInFlight: Promise<boolean> | null = null;

/**
 * Trades the refresh cookie for a new access token. Used on page load and when an access token expires.
 * The cookie is sent by the browser; this code never sees it.
 */
export async function refreshAccessToken(): Promise<boolean> {
  if (!refreshInFlight) {
    refreshInFlight = (async () => {
      try {
        const res = await fetch(`${BASE_URL}/auth/refresh`, {
          method: 'POST',
          headers: COOKIE_ENDPOINT_HEADERS,
          credentials: 'same-origin',
        });
        if (!res.ok) {
          // Only a real "no" ends the session. A sleeping server (502, 503...) must not log anyone out.
          if (res.status === 401 || res.status === 403) setTokens(null);
          return false;
        }
        const data = (await res.json()) as AuthResponse;
        setTokens({ accessToken: data.accessToken });
        return true;
      } catch {
        return false;
      } finally {
        refreshInFlight = null;
      }
    })();
  }
  return refreshInFlight;
}

interface RequestOptions {
  method?: string;
  /** A plain object is sent as JSON; a FormData is sent as multipart (the browser sets the boundary). */
  body?: unknown;
  idempotencyKey?: string;
  /** Internal: prevents infinite retry loops after a refresh attempt. */
  _retried?: boolean;
}

/** Sends the request with the login token, retrying once after a token refresh. Returns the raw response. */
async function send(path: string, options: RequestOptions): Promise<Response> {
  const tokens = getTokens();
  const headers: Record<string, string> = {};
  const isForm = typeof FormData !== 'undefined' && options.body instanceof FormData;
  if (!isForm) headers['Content-Type'] = 'application/json';
  if (tokens) headers.Authorization = `Bearer ${tokens.accessToken}`;
  if (options.idempotencyKey) headers['Idempotency-Key'] = options.idempotencyKey;

  let body: BodyInit | undefined;
  if (options.body === undefined) body = undefined;
  else if (isForm) body = options.body as FormData;
  else body = JSON.stringify(options.body);

  let res: Response;
  try {
    res = await fetch(`${BASE_URL}${path}`, { method: options.method ?? 'GET', headers, body });
  } catch {
    // The browser gives up with a bare "Load failed" when the server takes too long to answer.
    throw new ApiError({
      timestamp: new Date().toISOString(),
      status: 0,
      code: 'UNREACHABLE',
      message: `Could not reach the server. ${WAKING_MESSAGE}`,
    });
  }

  if (res.status === 401 && tokens && !options._retried) {
    const refreshed = await refreshAccessToken();
    if (refreshed) {
      return send(path, { ...options, _retried: true });
    }
  }
  return res;
}

async function failure(res: Response): Promise<ApiError> {
  const text = await res.text();
  let data: ApiErrorBody | undefined;
  try {
    data = text ? (JSON.parse(text) as ApiErrorBody) : undefined;
  } catch {
    data = undefined;
  }
  return new ApiError(
    data ?? {
      timestamp: new Date().toISOString(),
      status: res.status,
      code: 'UNKNOWN',
      message: [502, 503, 504].includes(res.status) ? WAKING_MESSAGE : 'Something went wrong',
    },
  );
}

export async function apiFetch<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const res = await send(path, options);
  if (res.status === 204) {
    return undefined as T;
  }
  if (!res.ok) {
    throw await failure(res);
  }
  const text = await res.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/** Fetches a file (CSV, receipt) as a Blob. The login token is needed, so a plain link would not work. */
export async function apiBlob(path: string): Promise<Blob> {
  const res = await send(path, {});
  if (!res.ok) {
    throw await failure(res);
  }
  return res.blob();
}
