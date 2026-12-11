import { describe, expect, it } from 'vitest';
import { bySeverity, relativeTime, truncate, uploadProblem, MAX_UPLOAD_BYTES } from './format';

const now = new Date('2026-12-11T12:00:00Z');

describe('relativeTime', () => {
  it('describes recent times in plain words', () => {
    expect(relativeTime(new Date(now.getTime() - 10_000).toISOString(), now)).toBe('just now');
    expect(relativeTime(new Date(now.getTime() - 5 * 60_000).toISOString(), now)).toBe('5 min ago');
    expect(relativeTime(new Date(now.getTime() - 3 * 3_600_000).toISOString(), now)).toBe('3 h ago');
    expect(relativeTime(new Date(now.getTime() - 2 * 86_400_000).toISOString(), now)).toBe('2 d ago');
  });

  it('falls back to the date for older times and to words for missing ones', () => {
    expect(relativeTime(new Date(now.getTime() - 90 * 86_400_000).toISOString(), now)).toBe('2026-09-12');
    expect(relativeTime(null, now)).toBe('never');
    expect(relativeTime('not a date', now)).toBe('unknown');
  });
});

describe('uploadProblem', () => {
  it('refuses empty files and files over the limit', () => {
    expect(uploadProblem({ name: 'a.json', size: 0 })).toBe('The file is empty.');
    expect(uploadProblem({ name: 'a.json', size: MAX_UPLOAD_BYTES + 1 })).toBe('The file is larger than 2 MB.');
  });

  it('accepts a file at the limit', () => {
    expect(uploadProblem({ name: 'a.json', size: MAX_UPLOAD_BYTES })).toBeNull();
  });
});

describe('bySeverity and truncate', () => {
  it('sorts the most urgent first', () => {
    expect(['LOW', 'CRITICAL', 'MEDIUM', 'HIGH'].sort((a, b) => bySeverity(a as never, b as never)))
      .toEqual(['CRITICAL', 'HIGH', 'MEDIUM', 'LOW']);
  });

  it('cuts long text with an ellipsis and leaves short text alone', () => {
    expect(truncate('short', 10)).toBe('short');
    expect(truncate('a long summary of the issue', 10)).toBe('a long su…');
  });
});
