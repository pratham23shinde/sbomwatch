import { ChangeDetectionStrategy, Component, DestroyRef, effect, inject, input, signal, untracked } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api } from '../../core/api';
import { SEVERITY_LABEL, truncate } from '../../core/format';
import { Advisory, ExposureView, Ecosystem, Page, Severity } from '../../core/models';
import { problemMessage } from '../../core/problem';
import { ReactIsland } from '../../shared/react-island';
import { pageTitle } from '../../shared/react-presets';
import { SeverityPill } from '../../shared/severity';

@Component({
  selector: 'app-advisories',
  imports: [RouterLink, SeverityPill, ReactIsland],
  templateUrl: './advisories.html',
  styleUrl: './advisories.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Advisories {
  /** Set from the ?id= query parameter, so links from a service open the right advisory. */
  readonly id = input<string | undefined>(undefined);

  private readonly api = inject(Api);
  protected readonly labels = SEVERITY_LABEL;
  protected readonly truncate = truncate;
  protected readonly title = pageTitle('Catalogue');

  protected readonly list = signal<Page<Advisory> | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly ecosystem = signal<Ecosystem | null>(null);
  protected readonly severity = signal<Severity | null>(null);
  protected readonly query = signal('');

  protected readonly selected = signal<Advisory | null>(null);
  protected readonly radius = signal<ExposureView[] | null>(null);
  protected readonly detailError = signal<string | null>(null);

  private searchTimer: ReturnType<typeof setTimeout> | undefined;

  constructor() {
    this.loadList();
    effect(() => {
      const id = this.id();
      untracked(() => {
        if (id) this.open(id);
      });
    });
    inject(DestroyRef).onDestroy(() => clearTimeout(this.searchTimer));
  }

  protected loadList(): void {
    this.api.advisories({ ecosystem: this.ecosystem(), severity: this.severity(), q: this.query().trim() }).subscribe({
      next: (page) => {
        this.list.set(page);
        this.error.set(null);
      },
      error: (e: unknown) => this.error.set(problemMessage(e, 'Advisories could not be loaded.')),
    });
  }

  protected onSearch(value: string): void {
    this.query.set(value);
    clearTimeout(this.searchTimer);
    this.searchTimer = setTimeout(() => this.loadList(), 250);
  }

  protected setEcosystem(value: string): void {
    this.ecosystem.set(value === 'ALL' ? null : (value as Ecosystem));
    this.loadList();
  }

  protected setSeverity(value: string): void {
    this.severity.set(value === 'ALL' ? null : (value as Severity));
    this.loadList();
  }

  protected open(id: string): void {
    this.detailError.set(null);
    this.radius.set(null);
    this.api.advisory(id).subscribe({
      next: (advisory) => {
        this.selected.set(advisory);
        this.api.blastRadius(advisory.id).subscribe({
          next: (rows) => this.radius.set(rows),
          error: (e: unknown) => this.detailError.set(problemMessage(e, 'Affected services could not be loaded.')),
        });
      },
      error: (e: unknown) => this.detailError.set(problemMessage(e, 'This advisory could not be found.')),
    });
  }
}
