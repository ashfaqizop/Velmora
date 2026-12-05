# Velmora Reimagined

Velmora's second interface, next to Material 3. Settings → Appearance picks
one, and the choice is stored on `<html data-ui>` by `lib/ui.svelte.ts`. The
plan is in `docs/reimagined.md`.

- `tokens.css` holds the colours, type and shapes, and recolours Material
  pages that haven't been rebuilt. It also turns Material's loading spinners
  into a dot-matrix loader.
- `kit/` holds the components. Each one follows the Motion setting.
- `shell/` holds the Dock, the top bar, the backdrop and the first-run welcome.

## Where the components come from

These are Velmora's own Svelte versions of effects from three libraries:

- [Magic UI](https://magicui.design) (MIT): Shimmer Button, Magic Card, Border
  Beam, Shine Border, Dock, Marquee, Number Ticker, Animated Shiny Text,
  Animated Gradient Text, Blur Fade, Dot Pattern, Particles, Meteors and
  Ripple.
- [React Bits](https://reactbits.dev): Aurora, Spotlight Card, Shiny Text,
  Gradient Text, Blur Text, Split Text, Count Up and Click Spark.
- The [Dot Matrix](https://dotmatrix.zzzzshawn.cloud) loaders.

They were written from scratch for Svelte 5 and plain CSS, with no React and
no Tailwind. React Bits and Dot Matrix have licences that don't allow
redistributing their code, so none of it is copied here. The Aurora shader
uses Ashima Arts' simplex noise (MIT).

The fonts are Geist and Geist Mono (OFL) for the interface, and Doto (OFL)
for the dot-matrix loader only.
