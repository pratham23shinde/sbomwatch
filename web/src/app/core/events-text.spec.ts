import { describe, expect, it } from 'vitest';
import { describeEvent } from './events-text';

const at = new Date('2026-12-11T10:00:00Z');

describe('describeEvent', () => {
  it('describes an opened exposure in one sentence', () => {
    const text = describeEvent({
      name: 'exposure.opened', at,
      data: { severity: 'CRITICAL', advisoryId: 'CVE-2021-44228', serviceName: 'payments', packageName: 'log4j-core', version: '2.14.1' },
    });
    expect(text).toBe('critical CVE-2021-44228 in payments: log4j-core 2.14.1.');
  });

  it('describes an upload with its counts', () => {
    const text = describeEvent({
      name: 'snapshot.ingested', at,
      data: { serviceName: 'checkout-api', format: 'NPM_LOCKFILE', componentCount: 412, exposuresOpened: 3 },
    });
    expect(text).toBe('checkout-api uploaded npm lockfile: 412 packages, 3 new exposures.');
  });

  it('gives a neutral line for an event it does not know, never the raw payload', () => {
    expect(describeEvent({ name: 'something.else', at, data: { secret: 'x' } })).toBe('Update received.');
  });

  it('tolerates missing fields without printing undefined', () => {
    const text = describeEvent({ name: 'exposure.opened', at, data: {} });
    expect(text).not.toContain('undefined');
  });
});
