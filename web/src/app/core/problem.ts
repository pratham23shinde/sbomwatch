import { HttpErrorResponse } from '@angular/common/http';

/** The message to show for a failed call: the server's own detail when it has one, a plain fallback otherwise. */
export function problemMessage(error: unknown, fallback: string): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) return 'The server cannot be reached right now.';
    const body = error.error as { detail?: unknown; errors?: unknown } | null;
    if (body && typeof body.detail === 'string') {
      const details = Array.isArray(body.errors) && body.errors.length ? ` ${body.errors.join('; ')}` : '';
      return body.detail + details;
    }
    if (error.status === 401) return 'Your key was not accepted. Sign in again.';
    if (error.status === 403) return 'Your key cannot do that.';
  }
  return fallback;
}
