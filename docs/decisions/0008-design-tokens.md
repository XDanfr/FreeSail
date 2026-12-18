# 0008 Design tokens, motion and focus

Date: 2026-12-17. Status: accepted (Phase 1 plan §6.3, §6.4 item 1, §6.6 and final review §4;
release 0.10, roadmap PR 14). Builds on [0007](0007-sizing.md).

## Scope
Roadmap row 14: "Tokens, `FsMotion`, reduced motion, `fsFocusable` / `fsPressable`, buttons, chips,
cards; applied to the top bar and buttons only (slide indicator)". Screens move onto the components
in roadmap PRs 18–20. (Originally one at a time with a screenshot check of each; since 2026-12-18 see
"Visual regression testing" in [ci.md](../ci.md).)

## What's there
**Tokens** (`ui/theme/`, sizes are getters, see 0007):
- `FsSpace`: spacing 4, 8, 12, 16, 20, 24, 32, 48 design px
- `FsRadius` / `FsShapes`: corners 12, 16, 22, 28 and full. Buttons keep their 14 px corner
  (`FsRadius.BUTTON`), off the scale on purpose so they don't change.
- `FsRoles`: Material 3 colour roles with today's values (`FsColors` stays the palette). They're
  also passed to tv-material3's colour scheme.
- `FsTypeScale`: Display 52, Headline 40, Title 34, Title small 26 (Space Grotesk); Heading 19, Body
  16, Label 15, Label small 13 (Inter). `FsType` now points at these.

**Motion** (`FsMotion`, `LocalFsMotion`):
- Springs:
  - `spatialFast` 0.9 / 1400
  - `spatialDefault` 0.8 / 700
  - `spatialSlow` 0.8 / 300
  - `spatialBouncy` 0.6 / 500, celebrations only
  - `effectsFast` 1.0 / 3800 and `effectsDefault` 1.0 / 1600, which never overshoot
- Tweens: 150, 300 and 450 ms with emphasized easing.
- Stagger: 30 ms per item, capped at 8 items.
- **Reduced motion:** when the TV's animator duration scale is 0, spatial specs snap, effects
  become a 150 ms fade, and the stagger is 0. The scale is read again each time the app resumes.

**Behaviours** (`ui/theme/Interaction.kt`):
- `fsFocusable`:
  - grows to 1.05 (`spatialFast`)
  - fades in the fill, a 2 dp edge and a glow (`effectsFast`). The glow is drawn rings, no blur.
  - grows the corners by 6 px (`spatialDefault`)
  - dims to 0.85 while a sibling in an `FsFocusGroup` has focus

  All of this is read in draw and `graphicsLayer` lambdas, so animating doesn't recompose.
- `fsPressable`:
  - squashes to 0.96 while OK is held
  - clicks on key-up, and only after the item's own key-down. The release of a press that started
    elsewhere, such as the one that opened the screen, does nothing. Held-key repeats are ignored.
  - Uses `onPreviewKeyEvent`, not touch. It must come before `fsFocusable` in the modifier chain.
  - Screen readers get a button with a click action.

**Components** (`ui/components/`):
- `FsSurface`
- `FsButton` with kinds Primary, Tonal (was Secondary), Ghost and Toggle
- `FsChip` and `ChipRow`
- `FsCard`

**Applied:**
- **Top bar:** tabs, Settings and Post. One white indicator slides between tabs (`spatialDefault`)
  and follows the selected tab's focus growth.
- **Every `FsButton`**, plus the download-progress button that takes the Install button's place.
- Everything else keeps `GlassSurface` until its screen moves over.

## Visible changes
Only on focus or press, as the plan intends:
- the glow
- 14 → 20 px corners on a focused button
- the press squash
- the sliding indicator
- other tabs dim slightly while one has focus

Unfocused screens match the previous build at 960×540 dp.

## Not done here
- **Not yet used:** chips and cards; the Toggle kind (meant for Like, in the expressive PR).
- **Frame timing on a low-end device** (Chromecast HD / Mi Box S class): not measured. The emulator
  renders too slowly to judge, for this build and the one before.
