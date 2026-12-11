/**
 * Shared props for React Bits components, so every page uses the same motion and surfaces.
 * Plain JSON: the island reads them when it mounts or when they change.
 */

/** Cards: a soft spotlight follows the pointer, with a faint border glow. */
export const CARD = {
  theme: 'light',
  spotlightColor: 'rgba(15, 92, 74, 0.10)',
  borderGlow: 0.6,
  intensity: 0.7,
};

/** Page titles: words rise in one after another, once on load. */
export function pageTitle(text: string) {
  return {
    text,
    tag: 'h1',
    splitType: 'words',
    effect: 'rise',
    trigger: 'load',
    delay: 60,
    mask: false,
    className: 'rb-title',
  };
}

/** Sections: fade and sharpen as they scroll into view. */
export const REVEAL = { blur: true, duration: 0.9, ease: 'power3.out', threshold: 0.12 };
