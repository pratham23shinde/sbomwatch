import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { ToastService } from '../core/toast';

@Component({
  selector: 'app-toast-stack',
  template: `
    <div class="toasts" role="status" aria-live="polite">
      @for (t of toasts.toasts(); track t.id) {
        <div class="toast">
          <span>{{ t.message }}</span>
          <button type="button" class="btn quiet small" (click)="toasts.dismiss(t.id)" aria-label="Dismiss">Close</button>
        </div>
      }
    </div>
  `,
  styles: `
    .toasts { position: fixed; right: 20px; bottom: 20px; display: grid; gap: 10px; z-index: 50; }
    .toast {
      display: flex; align-items: center; gap: 16px; min-width: 260px; max-width: 420px; padding: 10px 12px;
      background: var(--ink); color: #fff; border-radius: 6px; font-size: 13.5px;
    }
    .toast .btn { color: #cfd3d9; }
    .toast .btn:hover { color: #fff; background: rgba(255, 255, 255, 0.08); }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ToastStack {
  protected readonly toasts = inject(ToastService);
}
