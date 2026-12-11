import { describe, expect, it } from 'vitest';
import { SseParser } from './sse';

const fixed = new Date('2026-12-11T10:00:00Z');

describe('SseParser', () => {
  it('reads a complete frame into a named event', () => {
    const parser = new SseParser(() => fixed);
    const events = parser.push('event: exposure.opened\ndata: {"severity":"CRITICAL"}\n\n');
    expect(events).toEqual([{ name: 'exposure.opened', at: fixed, data: { severity: 'CRITICAL' } }]);
  });

  it('waits for a frame to finish when it arrives in pieces', () => {
    const parser = new SseParser(() => fixed);
    expect(parser.push('event: snapshot.ingested\nda')).toEqual([]);
    expect(parser.push('ta: {"componentCount":4}\n')).toEqual([]);
    const events = parser.push('\n');
    expect(events).toHaveLength(1);
    expect(events[0].data).toEqual({ componentCount: 4 });
  });

  it('ignores heartbeat comments and keeps going', () => {
    const parser = new SseParser(() => fixed);
    const events = parser.push(': keepalive\n\nevent: advisory.changed\ndata: {"servicesChecked":2}\n\n');
    expect(events.map((e) => e.name)).toEqual(['advisory.changed']);
  });

  it('drops a frame whose data is not JSON instead of showing it', () => {
    const parser = new SseParser(() => fixed);
    expect(parser.push('event: x\ndata: <script>alert(1)</script>\n\n')).toEqual([]);
  });

  it('joins multi-line data and accepts CRLF line endings', () => {
    const parser = new SseParser(() => fixed);
    const events = parser.push('event: a\r\ndata: {"a":\r\ndata: 1}\r\n\r\n');
    expect(events[0].data).toEqual({ a: 1 });
  });

  it('defaults the event name to message when none is given', () => {
    const parser = new SseParser(() => fixed);
    expect(parser.push('data: {"ok":true}\n\n')[0].name).toBe('message');
  });
});
