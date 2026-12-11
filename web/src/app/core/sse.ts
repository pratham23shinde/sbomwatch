import { LiveEvent } from './models';

/**
 * Reads Server-Sent Events frames from a text stream. The live feed is read with fetch, not
 * EventSource, because EventSource cannot send the key header. Frames can arrive split across
 * chunks, so the parser keeps whatever it has not yet seen a blank line for.
 */
export class SseParser {
  private buffer = '';

  constructor(private readonly now: () => Date = () => new Date()) {}

  push(chunk: string): LiveEvent[] {
    this.buffer += chunk.replace(/\r\n?/g, '\n');
    const events: LiveEvent[] = [];
    let end: number;
    while ((end = this.buffer.indexOf('\n\n')) >= 0) {
      const frame = this.buffer.slice(0, end);
      this.buffer = this.buffer.slice(end + 2);
      const event = this.parseFrame(frame);
      if (event) events.push(event);
    }
    return events;
  }

  private parseFrame(frame: string): LiveEvent | null {
    let name = 'message';
    const data: string[] = [];
    for (const line of frame.split('\n')) {
      if (line.startsWith(':') || line === '') continue; // comments are heartbeats
      const colon = line.indexOf(':');
      const field = colon < 0 ? line : line.slice(0, colon);
      const value = colon < 0 ? '' : line.slice(colon + 1).replace(/^ /, '');
      if (field === 'event') name = value;
      if (field === 'data') data.push(value);
    }
    if (data.length === 0) return null;
    try {
      const parsed = JSON.parse(data.join('\n')) as unknown;
      const payload = typeof parsed === 'object' && parsed !== null ? (parsed as Record<string, unknown>) : {};
      return { name, at: this.now(), data: payload };
    } catch {
      return null; // a frame that is not JSON is dropped, never shown
    }
  }
}
