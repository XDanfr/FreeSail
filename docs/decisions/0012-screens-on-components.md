# 0012 Every screen on the shared components, with shimmer and reveal

Date: 2026-12-18. Status: accepted.

Sources: roadmap 0.10 item 18 ("Screens moved to the components, with expressive set items 1, 4, 6"). Builds on [0008](0008-design-tokens.md).

## Components
- `GlassSurface` and `Segmented` are gone. Everything focusable is an `FsSurface` or built on it, so focus, press and dimming behave the same everywhere. `DesignTokensTest` fails if a screen brings its own.
- The exceptions are the intro video, the screenshot viewer and the search field, which handle keys themselves.
- New in `ui/components/`:
  - `AppTile` and `AppGrid` (Browse and Search share one grid with paging)
  - `FsRow` (Charts, My apps)
  - `FsLink` ("See all", "Back")
  - `SkeletonBlock` and `Shimmer`
- `FsSurface` can draw its edge on top of its content (`edgeOnTop`), for pictures that fill it.

## Expressive items
- **1, focus and press:** now on every screen. Home's row dims its other tiles; grids don't.
- **4, loading:**
  - **Shimmer:** one wave of light crosses all placeholders together, replacing a pulse per block. Only blocks under the wave draw it.
  - **Reveal:** when content replaces a skeleton, rows and tiles fade in and rise 12 px, 30 ms apart, at most 8 steps. Content shown from memory, Back from an app page and items scrolled to later don't animate.
  - With animations turned off, the shimmer is still and items appear at once.
- **6, sliding tab indicator:** done in 0008.

## Visible changes at rest or on focus
- My apps rows no longer grow on focus. At full width, 5% pushed them past the screen margins.
- Go on Enter code uses the dark text of other primary buttons once the code is long enough.
- Charts rows have no glow: they sit closer together than the glow is wide.

## A trap
A `ChipRow` scrolls, so the remote's focus search treats it as one wide block. Down from the Charts tab then went to Settings. The chosen chip is now the top bar's Down target, as on Browse. Do the same for any chip row right under the top bar.

## Not done here
- The app page's cards don't have the reveal.
- The install button's motion, the like toggle and number rolls (item 22).
- Frame timing on a low-end TV. The emulator needs about 2 seconds a frame on the previous build too, so it can't show a difference.
