import { ChangeDetectionStrategy, Component, computed, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ReactIsland } from '../../shared/react-island';

/** Props for the React Bits components on this page. Plain JSON, read once at mount. */
const HERO_TITLE = {
  text: 'Find every service that ships a vulnerable package.',
  delay: 80,
  direction: 'bottom',
  stepDuration: 0.5,
  animateBy: 'words',
};
const MAGNET = { padding: 28, magnetStrength: 0.3, maxOffset: 10 };
const REVEAL = { blur: true, duration: 0.9, ease: 'power3.out', threshold: 0.12 };
const HERO_CURSOR = {
  targetSelector: 'a, button, .spot-target',
  cursorColor: '#16181c',
  cursorColorOnTarget: '#0f5c4a',
  size: 40,
  cornerSize: 10,
  thickness: 1.5,
  dotSize: 5,
  blendMode: 'normal',
  spinDuration: 60,
  hoverDuration: 0.2,
  parallaxOn: true,
  hideDefaultCursor: true,
  showLabel: false,
  clickEffect: false,
  matchRadius: true,
};

function cursorAllowed(): boolean {
  return typeof matchMedia === 'function' && matchMedia('(pointer: fine)').matches && !matchMedia('(prefers-reduced-motion: reduce)').matches;
}

const CLOUD = {
  count: 60000,
  loopSeconds: 30,
  shapeEvery: 10,
  shapeHold: 6,
  gatherSeconds: 4.2,
  releaseSeconds: 4.6,
  ground: '#d9dbde',
  textZone: 0.46,
};
const RAYS = { raysOrigin: 'top-center', raysColor: '#7fc4ab', raysSpeed: 0.8, lightSpread: 0.6, rayLength: 1.6, followMouse: true, mouseInfluence: 0.08, intro: true };
const CARD = { theme: 'light', spotlightColor: 'rgba(15, 92, 74, 0.10)', borderGlow: 0.6, intensity: 0.7 };

@Component({
  selector: 'app-landing',
  imports: [RouterLink, ReactIsland],
  templateUrl: './landing.html',
  styleUrl: './landing.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Landing {
  protected readonly heroTitle = HERO_TITLE;
  protected readonly magnet = MAGNET;
  protected readonly reveal = REVEAL;
  protected readonly card = CARD;
  protected readonly cloud = CLOUD;
  protected readonly rays = RAYS;
  /** The custom cursor lives only over the hero, on fine pointers, without reduced motion. */
  protected readonly inHero = signal(false);
  protected readonly heroCursor = computed(() => this.inHero() && cursorAllowed());
  protected readonly cursor = HERO_CURSOR;
}
