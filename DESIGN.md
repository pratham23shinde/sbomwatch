# SBOMwatch design notes

## Sources

- **Layout and surfaces:** getdesign.md, the Cursor DESIGN.md (warm canvas, hairline rules, one accent, mono for code). Taken from `getdesign add cursor`.
- **Typography:** interfaces.dev cheat sheet. Balanced headings (`text-wrap: balance`), pretty paragraph wraps, a 68ch measure for prose, tabular figures in tables and counters.
- **Motion:** React Bits, used broadly. The components are copied unmodified into `web/react/bits/` and mounted from Angular through `app-rb` (`web/src/app/shared/react-island.ts`).

## Components in use

| Where | Component |
| --- | --- |
| Page titles | SplitText (words rise on load) |
| Hero headline | BlurText |
| Cards and KPIs | SpotlightCard (light theme, pointer spotlight) |
| Counters | CountUp |
| Live activity | AnimatedList |
| Primary call to action | Magnet |
| Section reveals | FadeContent |
| Wordmark | ShinyText (on hover) |

GradientText and the rest of the registry are available in `react/entry.tsx`.

## Rules for new UI

- Premium means restraint: one accent colour, hairline borders, no shadows, sharp type.
- Gaps stay tight. Panels and cards are 12 to 16px apart. A section takes 48px of vertical padding at most.
- Motion is purposeful: one entrance per page, reveals on scroll, counters and live lists. Reduced-motion turns all of it off.
- Severity colours carry meaning only. Do not use them as decoration.
- Numbers and codes use tabular figures.
- Props for React Bits must be plain JSON, and objects passed from templates must be literals or signals. A function call in a template creates a new object each check, which re-mounts the component.
