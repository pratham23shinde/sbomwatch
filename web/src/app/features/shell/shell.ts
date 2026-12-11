import { ChangeDetectionStrategy, Component, DestroyRef, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { LiveFeed } from '../../core/live-feed';
import { ReactIsland } from '../../shared/react-island';
import { ToastStack } from '../../shared/toast-stack';

/** The console frame: navigation and the live connection state. */
@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, ToastStack, ReactIsland],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Shell {
  protected readonly live = inject(LiveFeed);
  protected readonly wordmark = { text: 'SBOMwatch', color: '#16181c', shineColor: '#0f5c4a', speed: 3.5, trigger: 'hover' };

  constructor() {
    this.live.start();
    inject(DestroyRef).onDestroy(() => this.live.stop());
  }
}
