import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  OnDestroy,
  effect,
  input,
  untracked,
  viewChild,
} from '@angular/core';

/** The API that public/react/react-bits.js registers on window (built from react/entry.tsx). */
export interface SbomReact {
  mount(element: HTMLElement, name: string, props?: Record<string, unknown>, slot?: HTMLElement | null): boolean;
  unmount(element: Element): void;
  components: string[];
}

declare global {
  interface Window {
    SbomReact?: SbomReact;
  }
}

const BUNDLE_JS = '/react/react-bits.js';
const BUNDLE_CSS = '/react/react-bits.css';
let bundle: Promise<SbomReact> | null = null;

/** Loads the stylesheet and the script once. A failed load is retried by the next island. */
export function loadReactIsland(): Promise<SbomReact> {
  if (window.SbomReact) return Promise.resolve(window.SbomReact);
  bundle ??= new Promise<SbomReact>((resolve, reject) => {
    if (!document.querySelector(`link[href="${BUNDLE_CSS}"]`)) {
      const link = document.createElement('link');
      link.rel = 'stylesheet';
      link.href = BUNDLE_CSS;
      document.head.appendChild(link);
    }
    const script = document.createElement('script');
    script.src = BUNDLE_JS;
    script.async = true;
    script.onload = () => {
      if (window.SbomReact) resolve(window.SbomReact);
      else reject(new Error('React bundle loaded without registering.'));
    };
    script.onerror = () => {
      bundle = null;
      script.remove();
      reject(new Error('React bundle failed to load.'));
    };
    document.head.appendChild(script);
  });
  return bundle;
}

/**
 * Hosts one React Bits component. Projected Angular content is handed to wrapper components
 * such as SpotlightCard or Magnet. Without the bundle, that content stays visible as it is.
 * When the name or props change, the component is mounted again with the new values.
 */
@Component({
  selector: 'app-rb',
  template: `
    <div #host class="rb-host"></div>
    <div #slot class="rb-slot"><ng-content /></div>
  `,
  styles: `
    :host { display: block; }
    .rb-slot { display: contents; }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ReactIsland implements OnDestroy {
  /** A name from the React registry: blur-text, split-text, count-up, spotlight-card and so on. */
  readonly name = input.required<string>();
  /** Plain JSON props for the component. */
  readonly props = input<Record<string, unknown>>({});

  private readonly host = viewChild<ElementRef<HTMLElement>>('host');
  private readonly slot = viewChild<ElementRef<HTMLElement>>('slot');
  private destroyed = false;
  private sequence = 0;
  private mounted: { react: SbomReact; element: HTMLElement } | null = null;

  constructor() {
    effect(() => {
      const host = this.host()?.nativeElement;
      const slot = this.slot()?.nativeElement;
      const name = this.name();
      const props = this.props();
      if (!host || !slot) return;
      untracked(() => void this.mount(host, slot, name, props));
    });
  }

  private async mount(host: HTMLElement, slot: HTMLElement, name: string, props: Record<string, unknown>): Promise<void> {
    const token = ++this.sequence;
    const react = await loadReactIsland().catch(() => null);
    // A newer mount or a destroy has started since this one, so this one is stale.
    if (!react || this.destroyed || token !== this.sequence) return;
    if (react.mount(host, name, props, slot)) this.mounted = { react, element: host };
  }

  ngOnDestroy(): void {
    this.destroyed = true;
    if (this.mounted) this.mounted.react.unmount(this.mounted.element);
  }
}
