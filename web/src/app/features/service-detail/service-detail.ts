import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';
import { Api } from '../../core/api';
import { relativeTime, SEVERITY_LABEL, uploadProblem } from '../../core/format';
import {
  ComponentView, ExposureStatus, ExposureView, Page, ServiceSummary, Severity, SnapshotResult, SnapshotView,
} from '../../core/models';
import { problemMessage } from '../../core/problem';
import { CONSOLE_CAN_WRITE } from '../../core/access';
import { ToastService } from '../../core/toast';
import { ReactIsland } from '../../shared/react-island';
import { SeverityPill } from '../../shared/severity';

const PAGE_SIZE = 50;
const REASON_MIN = 10;
const PERSON_PATTERN = /^[\p{L}\p{N} .'-]{1,60}$/u;

@Component({
  selector: 'app-service-detail',
  imports: [DecimalPipe, RouterLink, SeverityPill, ReactIsland],
  templateUrl: './service-detail.html',
  styleUrl: './service-detail.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ServiceDetail {
  readonly id = input.required<string>();

  private readonly api = inject(Api);
  private readonly router = inject(Router);
  private readonly toasts = inject(ToastService);
  protected readonly canWrite = CONSOLE_CAN_WRITE;
  protected readonly relative = relativeTime;
  protected readonly labels = SEVERITY_LABEL;
  protected readonly pageSize = PAGE_SIZE;

  protected readonly service = signal<ServiceSummary | null>(null);
  protected readonly notFound = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly snapshots = signal<SnapshotView[]>([]);
  protected readonly uploading = signal(false);
  protected readonly uploadNote = signal<string | null>(null);
  protected readonly uploadError = signal<string | null>(null);

  protected readonly status = signal<ExposureStatus | null>('OPEN');
  protected readonly severity = signal<Severity | null>(null);
  protected readonly exposures = signal<Page<ExposureView> | null>(null);
  protected readonly exposurePage = signal(0);

  protected readonly decidingId = signal<string | null>(null);
  protected readonly decidingBy = signal('');
  protected readonly decidingReason = signal('');
  protected readonly decidingError = signal<string | null>(null);
  protected readonly deciding = signal(false);

  protected readonly componentQuery = signal('');
  protected readonly components = signal<Page<ComponentView> | null>(null);
  protected readonly componentPage = signal(0);

  protected readonly confirmingDelete = signal(false);
  protected readonly confirmName = signal('');
  protected readonly deleting = signal(false);

  protected readonly canConfirmDelete = computed(() => {
    const s = this.service();
    return !!s && this.confirmName().trim() === s.name && !this.deleting();
  });

  protected readonly openTotal = computed(() => {
    const s = this.service();
    return s ? s.openBySeverity.CRITICAL + s.openBySeverity.HIGH + s.openBySeverity.MEDIUM + s.openBySeverity.LOW : 0;
  });

  protected readonly activeSnapshot = computed(() => this.snapshots().find((s) => s.active) ?? null);

  protected load(): void {
    this.api.service(this.id()).subscribe({
      next: (s) => {
        this.service.set(s);
        this.notFound.set(false);
        this.error.set(null);
        this.loadExposures();
        this.loadComponents();
        this.refreshSnapshots();
      },
      error: (e: unknown) => {
        if (e instanceof HttpErrorResponse && e.status === 404) {
          this.notFound.set(true);
        } else {
          this.error.set(problemMessage(e, 'This service could not be loaded.'));
        }
      },
    });
  }

  constructor() {
    // Reloads when the route's service id changes, not only on first render.
    effect(() => {
      this.id();
      untracked(() => this.load());
    });
  }

  protected refreshSnapshots(): void {
    this.api.snapshots(this.id()).subscribe({
      next: (list) => this.snapshots.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e, 'Snapshots could not be loaded.')),
    });
  }

  protected setStatus(value: string): void {
    this.status.set(value === 'ALL' ? null : (value as ExposureStatus));
    this.exposurePage.set(0);
    this.loadExposures();
  }

  protected setSeverity(value: string): void {
    this.severity.set(value === 'ALL' ? null : (value as Severity));
    this.exposurePage.set(0);
    this.loadExposures();
  }

  protected pageExposures(delta: number): void {
    this.exposurePage.update((p) => Math.max(0, p + delta));
    this.loadExposures();
  }

  protected loadExposures(): void {
    this.api.serviceExposures(this.id(), this.status(), this.severity(), this.exposurePage(), PAGE_SIZE).subscribe({
      next: (page) => this.exposures.set(page),
      error: (e: unknown) => this.error.set(problemMessage(e, 'Exposures could not be loaded.')),
    });
  }

  protected searchComponents(value: string): void {
    this.componentQuery.set(value);
    this.componentPage.set(0);
    this.loadComponents();
  }

  protected pageComponents(delta: number): void {
    this.componentPage.update((p) => Math.max(0, p + delta));
    this.loadComponents();
  }

  protected loadComponents(): void {
    this.api.components(this.id(), this.componentQuery(), this.componentPage(), PAGE_SIZE).subscribe({
      next: (page) => this.components.set(page),
      error: (e: unknown) => this.error.set(problemMessage(e, 'Packages could not be loaded.')),
    });
  }

  protected chooseFile(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (file) this.upload(file);
  }

  protected dropFile(event: DragEvent): void {
    event.preventDefault();
    const file = event.dataTransfer?.files?.[0];
    if (file) this.upload(file);
  }

  private upload(file: File): void {
    const problem = uploadProblem(file);
    this.uploadNote.set(null);
    if (problem) {
      this.uploadError.set(problem);
      return;
    }
    this.uploading.set(true);
    this.uploadError.set(null);
    this.api.upload(this.id(), file).subscribe({
      next: (result) => {
        this.uploading.set(false);
        this.uploadNote.set(this.describeResult(result));
        this.refreshAfterChange();
      },
      error: (e: unknown) => {
        this.uploading.set(false);
        this.uploadError.set(problemMessage(e, 'The file could not be read.'));
      },
    });
  }

  private describeResult(r: SnapshotResult): string {
    const opened = r.exposuresOpened === 1 ? '1 new exposure' : `${r.exposuresOpened} new exposures`;
    const skipped = r.skipped ? `, ${r.skipped} skipped` : '';
    return `${r.format} read: ${r.componentCount} packages${skipped}. ${opened}, ${r.openExposures} open now.`;
  }

  private refreshAfterChange(): void {
    this.exposurePage.set(0);
    this.loadExposures();
    this.loadComponents();
    this.refreshSnapshots();
    this.api.service(this.id()).subscribe((s) => this.service.set(s));
  }

  protected startDeciding(exposure: ExposureView): void {
    this.decidingId.set(exposure.id);
    this.decidingReason.set('');
    this.decidingError.set(null);
  }

  protected stopDeciding(): void {
    this.decidingId.set(null);
  }

  protected acknowledge(exposure: ExposureView): void {
    const by = this.decidingBy().trim();
    const reason = this.decidingReason().trim();
    if (!PERSON_PATTERN.test(by)) {
      this.decidingError.set('Enter your name, up to 60 letters.');
      return;
    }
    if (reason.length < REASON_MIN) {
      this.decidingError.set(`Give a reason of at least ${REASON_MIN} characters.`);
      return;
    }
    this.deciding.set(true);
    this.api.acknowledge(exposure.id, by, reason).subscribe({
      next: () => {
        this.deciding.set(false);
        this.decidingId.set(null);
        this.toasts.show(`${exposure.packageName} ${exposure.version} acknowledged`);
        this.loadExposures();
      },
      error: (e: unknown) => {
        this.deciding.set(false);
        this.decidingError.set(problemMessage(e, 'The decision could not be saved.'));
      },
    });
  }

  protected reopen(exposure: ExposureView): void {
    const by = this.decidingBy().trim();
    if (!PERSON_PATTERN.test(by)) {
      this.toasts.show('Enter your name in the acknowledge form first, then reopen.');
      return;
    }
    this.api.reopen(exposure.id, by).subscribe({
      next: () => {
        this.toasts.show(`${exposure.packageName} ${exposure.version} is open again`);
        this.loadExposures();
      },
      error: (e: unknown) => this.toasts.show(problemMessage(e, 'The exposure could not be reopened.')),
    });
  }

  protected removeService(): void {
    const s = this.service();
    if (!s || !this.canConfirmDelete()) return;
    this.deleting.set(true);
    this.api.deleteService(s.id).subscribe({
      next: () => void this.router.navigateByUrl('/services'),
      error: (e: unknown) => {
        this.deleting.set(false);
        this.error.set(problemMessage(e, 'The service could not be removed.'));
      },
    });
  }

  protected exposureDecision(exposure: ExposureView): string {
    if (exposure.status === 'ACKNOWLEDGED' && exposure.decidedBy) {
      return `${exposure.decidedBy}, ${this.relative(exposure.decidedAt)}`;
    }
    if (exposure.status === 'RESOLVED' && exposure.resolvedAt) {
      return `Resolved ${this.relative(exposure.resolvedAt)}`;
    }
    return '';
  }
}
