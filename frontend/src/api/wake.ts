/**
 * Render's free server sleeps when unused. Requests to our own /api are passed on by Vercel and do not
 * always wake it, so as soon as the page opens the visitor's browser also calls the server directly.
 * The reply is ignored; the point is only that the request arrives.
 */
export function wakeServer(host: string = window.location.hostname): void {
  if (!host.endsWith('.vercel.app')) return; // local development and Docker have no sleeping server
  fetch('https://expense-splitter-2q19.onrender.com/v3/api-docs', { mode: 'no-cors', cache: 'no-store' }).catch(
    () => {
      // Nothing to do: the normal requests will report any problem.
    },
  );
}
