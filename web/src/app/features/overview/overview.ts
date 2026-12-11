import { ChangeDetectionStrategy, Component, DestroyRef, computed, effect, inject, signal, untracked } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { Api } from '../../core/api';
import { describeEvent, REFRESHING_EVENTS } from '../../core/events-text';
import { SEVERITY_LABEL, relativeTime } from '../../core/format';
import { LiveFeed } from '../../core/live-feed';
import { Overview as OverviewData, SEVERITIES, ServiceSummary } from '../../core/models';
import { problemMessage } from '../../core/problem';
import { ReactIsland } from '../../shared/react-island';
import { CARD, pageTitle } from '../../shared/react-presets';
import { SeverityPill } from '../../shared/severity';

@Component({
  selector: 'app-overview',
  imports: [DecimalPipe, RouterLink, ReactIsland],
  templateUrl: './overview.html',
  styleUrl: './overview.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Overview {
  private readonly api = inject(Api);
  protected readonly live = inject(LiveFeed);
  protected readonly describe = describeEvent;
  protected readonly relative = relativeTime;
  protected readonly labels = SEVERITY_LABEL;
  protected readonly severities = SEVERITIES;
  protected readonly card = CARD;
  protected readonly title = pageTitle('Open exposure across your services');

  /** The live feed, one line per event, newest first. */
  protected readonly feed = computed(() => ({
    items: this.live.events().map((event) => `${event.at.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' })}  ${this.describe(event)}`),
    animation: 'fade',
    theme: 'light',
    frame: false,
    showGradients: false,
    displayScrollbar: false,
    enableArrowNavigation: false,
    selectOnHover: false,
    maxHeight: 300,
    width: '100%',
    radius: 6,
    gap: 4,
  }));

  protected readonly overview = signal<OverviewData | null>(null);
  protected readonly services = signal<ServiceSummary[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);

  /** Each service's bar is scaled against the busiest service, so the eye compares like with like. */
  protected readonly bars = computed(() => {
    const list = this.services();
    const totals = list.map((s) => this.total(s));
    const max = Math.max(1, ...totals);
    return list.map((s, i) => ({
      id: s.id,
      name: s.name,
      total: totals[i],
      width: (totals[i] / max) * 100,
      segments: SEVERITIES.map((severity) => {
        const count = s.openBySeverity[severity] ?? 0;
        return { severity, count, share: totals[i] ? (count / totals[i]) * 100 : 0 };
      }),
    }));
  });

  private refreshTimer: ReturnType<typeof setTimeout> | undefined;

  constructor() {
    this.load();
    // Refreshes wait a moment so a burst of events from one upload causes one reload, not many.
    effect(() => {
      const latest = this.live.events()[0];
      if (!latest || !REFRESHING_EVENTS.has(latest.name)) return;
      untracked(() => this.scheduleRefresh());
    });
    inject(DestroyRef).onDestroy(() => clearTimeout(this.refreshTimer));
  }

  protected severityCount(severity: (typeof SEVERITIES)[number]): number {
    return this.overview()?.openBySeverity[severity] ?? 0;
  }

  protected load(): void {
    forkJoin({ overview: this.api.overview(), services: this.api.services() }).subscribe({
      next: ({ overview, services }) => {
        this.overview.set(overview);
        this.services.set(services);
        this.error.set(null);
        this.loading.set(false);
      },
      error: (e: unknown) => {
        this.error.set(problemMessage(e, 'The overview could not be loaded.'));
        this.loading.set(false);
      },
    });
  }

  private scheduleRefresh(): void {
    clearTimeout(this.refreshTimer);
    this.refreshTimer = setTimeout(() => this.load(), 400);
  }

  private total(s: ServiceSummary): number {
    return SEVERITIES.reduce((sum, severity) => sum + (s.openBySeverity[severity] ?? 0), 0);
  }
}
