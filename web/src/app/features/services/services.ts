import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { Api } from '../../core/api';
import { relativeTime } from '../../core/format';
import { ServiceSummary, Tier } from '../../core/models';
import { problemMessage } from '../../core/problem';
import { CONSOLE_CAN_WRITE } from '../../core/access';
import { ReactIsland } from '../../shared/react-island';
import { pageTitle } from '../../shared/react-presets';

const NAME_PATTERN = /^[a-z0-9][a-z0-9-]{1,58}[a-z0-9]$/;
const OWNER_PATTERN = /^[\p{L}\p{N} .,'&()/_-]{1,80}$/u;

@Component({
  selector: 'app-services',
  imports: [DecimalPipe, RouterLink, ReactIsland],
  templateUrl: './services.html',
  styleUrl: './services.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Services {
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  protected readonly canWrite = CONSOLE_CAN_WRITE;
  protected readonly relative = relativeTime;

  protected readonly services = signal<ServiceSummary[]>([]);
  protected readonly title = computed(() =>
    pageTitle(`${this.services().length.toLocaleString('en-US')} services`),
  );
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly query = signal('');
  protected readonly filtered = computed(() => {
    const q = this.query().trim().toLowerCase();
    return q ? this.services().filter((s) => s.name.includes(q) || s.owner.toLowerCase().includes(q)) : this.services();
  });

  protected readonly creating = signal(false);
  protected readonly saving = signal(false);
  protected readonly formError = signal<string | null>(null);
  protected readonly name = signal('');
  protected readonly owner = signal('');
  protected readonly tier = signal<Tier>('STANDARD');

  constructor() {
    this.load();
  }

  protected load(): void {
    this.api.services().subscribe({
      next: (list) => {
        this.services.set(list);
        this.loading.set(false);
        this.error.set(null);
      },
      error: (e: unknown) => {
        this.error.set(problemMessage(e, 'Services could not be loaded.'));
        this.loading.set(false);
      },
    });
  }

  protected openCount(s: ServiceSummary): number {
    return s.openBySeverity.CRITICAL + s.openBySeverity.HIGH + s.openBySeverity.MEDIUM + s.openBySeverity.LOW;
  }

  protected create(event: Event): void {
    event.preventDefault();
    const name = this.name().trim();
    const owner = this.owner().trim();
    if (!NAME_PATTERN.test(name)) {
      this.formError.set('Use 3 to 60 lowercase letters, digits or hyphens for the name.');
      return;
    }
    if (!OWNER_PATTERN.test(owner)) {
      this.formError.set('Give the owning team, up to 80 letters, digits or simple punctuation.');
      return;
    }
    this.saving.set(true);
    this.formError.set(null);
    this.api.createService({ name, owner, tier: this.tier() }).subscribe({
      next: (created) => {
        this.saving.set(false);
        this.creating.set(false);
        this.name.set('');
        this.owner.set('');
        void this.router.navigate(['/services', created.id]);
      },
      error: (e: unknown) => {
        this.saving.set(false);
        this.formError.set(problemMessage(e, 'The service could not be created.'));
      },
    });
  }
}
