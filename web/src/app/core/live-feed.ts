import { Injectable, inject, signal } from '@angular/core';
import { SseParser } from './sse';
import { LiveEvent } from './models';

const MAX_EVENTS = 50;
const MAX_RETRY_MS = 30_000;

/**
 * The live activity stream. It is read with fetch so the key travels in a header, never in the
 * URL. When the connection drops it reconnects with a growing pause, up to half a minute.
 */
@Injectable({ providedIn: 'root' })
export class LiveFeed {
  readonly events = signal<LiveEvent[]>([]);
  readonly connected = signal(false);
  private controller: AbortController | null = null;

  start(): void {
    if (this.controller) return;
    this.controller = new AbortController();
    void this.run(this.controller.signal);
  }

  stop(): void {
    this.controller?.abort();
    this.controller = null;
    this.connected.set(false);
    this.events.set([]);
  }

  private async run(signal: AbortSignal): Promise<void> {
    let retry = 1000;
    while (!signal.aborted) {
      try {
        const response = await fetch('/api/events', {
          headers: { Accept: 'text/event-stream' },
          cache: 'no-store',
          signal,
        });
        if (!response.ok || !response.body) throw new Error(`status ${response.status}`);
        this.connected.set(true);
        retry = 1000;
        const reader = response.body.pipeThrough(new TextDecoderStream()).getReader();
        const parser = new SseParser();
        for (;;) {
          const { value, done } = await reader.read();
          if (done) break;
          for (const event of parser.push(value)) {
            this.events.update((list) => [event, ...list].slice(0, MAX_EVENTS));
          }
        }
      } catch {
        if (signal.aborted) return;
      }
      this.connected.set(false);
      await pause(retry, signal);
      retry = Math.min(retry * 2, MAX_RETRY_MS);
    }
  }
}

function pause(ms: number, signal: AbortSignal): Promise<void> {
  return new Promise((resolve) => {
    const timer = setTimeout(resolve, ms);
    signal.addEventListener('abort', () => {
      clearTimeout(timer);
      resolve();
    }, { once: true });
  });
}
