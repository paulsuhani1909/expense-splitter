import { ApiError } from '../api/client';

export function errorMessage(err: unknown): string {
  if (err instanceof ApiError) return err.message;
  if (err instanceof Error) return err.message;
  return 'Something went wrong. Please try again.';
}

export function ErrorText({ error }: { error: unknown }) {
  if (!error) return null;
  return <p className="error-text">{errorMessage(error)}</p>;
}
