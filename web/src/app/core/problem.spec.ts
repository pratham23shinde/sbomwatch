import { HttpErrorResponse } from '@angular/common/http';
import { describe, expect, it } from 'vitest';
import { problemMessage } from './problem';

const failure = (status: number, error: unknown) => new HttpErrorResponse({ status, error });

describe('problemMessage', () => {
  it('shows the server detail and its field errors', () => {
    const message = problemMessage(failure(400, { detail: 'Some fields are invalid', errors: ['name: too short'] }), 'fallback');
    expect(message).toBe('Some fields are invalid name: too short');
  });

  it('explains a missing or refused key in plain words', () => {
    expect(problemMessage(failure(401, null), 'fallback')).toBe('Your key was not accepted. Sign in again.');
    expect(problemMessage(failure(403, null), 'fallback')).toBe('Your key cannot do that.');
  });

  it('says when the server cannot be reached', () => {
    expect(problemMessage(failure(0, null), 'fallback')).toBe('The server cannot be reached right now.');
  });

  it('uses the fallback for anything it does not recognise, with no internals', () => {
    expect(problemMessage(new Error('boom at Foo.java:12'), 'Could not save.')).toBe('Could not save.');
    expect(problemMessage(failure(500, '<html>trace</html>'), 'Could not save.')).toBe('Could not save.');
  });
});
