import { getTokens, setTokens } from './tokenStore';
import type { ApiErrorBody, AuthResponse } from './types';

const BASE_URL: string = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api/v1';

/** Tells the server to end this session. Best effort: the person is logged out here either way. */
export async function endSessionOnServer(refreshToken: string): Promise<void> {
  try {
    await fetch(`${BASE_URL}/auth/logout`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken }),
    });
  } catch {
    // Offline or the server is asleep: nothing more to do.
  }
}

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

async function refreshAccessToken(): Promise<boolean> {
  const tokens = getTokens();
  if (!tokens) return false;
  if (!refreshInFlight) {
    refreshInFlight = (async () => {
      try {
        const res = await fetch(`${BASE_URL}/auth/refresh`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ refreshToken: tokens.refreshToken }),
        });
        if (!res.ok) {
          setTokens(null);
          return false;
        }
        const data = (await res.json()) as AuthResponse;
        setTokens({ accessToken: data.accessToken, refreshToken: data.refreshToken });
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

  const res = await fetch(`${BASE_URL}${path}`, { method: options.method ?? 'GET', headers, body });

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
      message: 'Something went wrong',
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
