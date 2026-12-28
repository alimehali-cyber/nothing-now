# Design system — spatial liquid glass

YAL's interface is built as two layers, after visionOS (WWDC25,
"Meet Liquid Glass" [1], Apple Newsroom [2]):

- **Content layer** — the training content itself: the 3D player
  edge-to-edge, lists, charts, text.
- **Control layer** — translucent glass floating *above* the content:
  cards, the Dock, buttons, pills. Glass never stacks on glass; elements
  inside a glass surface use flat tints, per Apple's guidance [1].

Everything floats on `AuroraBackground` — a dark room with drifting
ambient light (azure/mint/lilac orbs, a diagonal light shaft, dust
motes) on Midnight so glass always has something to refract visually,
or a bright, airy daylight wash (ice blue, a whisper of burgundy,
navy at the foot) on Pretty.

## Two themes: Midnight and Pretty

`Palette` is one token table per theme — **Midnight** (the original
dark sky) and **Pretty** (clean light: white space, ice blue, navy
ink, burgundy accents, roomier cards at 26dp padding). The choice is
persisted as `themeMode` in meta (`AppData.themeMode`, no schema
change) and picked from Profile → Appearance, whose cards preview
themselves with literal swatches so they read true in either mode.
Semantic hues (mint/azure/amber…) keep their family in both themes
but darken on Pretty for legibility on white. `YalTheme` swaps the
Material scheme and the `Palette` table together; system-bar icon
tint follows.

## Corners: squircle on big cards, pills on controls, concentric

Apple uses continuous corners — superellipses where the curve leaves
the straight edge gradually — and concentric radii (inner radius =
outer radius − padding) so nested shapes stay parallel [1][3].
In YAL the squircle is reserved for **large surfaces** — glass cards
(≥24dp) and the 3D player. Everything smaller is a plain rounded
rect, and buttons, pills and the Dock are true capsules
(`RoundedCornerShape(50)`). Squircles everywhere read as mush; used
only where a surface is big enough to feel the continuous curve,
they read as premium. `ui/theme/Squircle.kt` implements the shape as
a Compose `Shape` (superellipse exponent 4); `Modifier.glass`
enforces the ≥24dp rule, and Material `Shapes` stays rounded-rect
because this Compose version requires `CornerBasedShape` there.

## The glass material (`Glass.kt` → `Modifier.glass`)

Layers, back to front:

1. **Squircle shadow** — deep, soft, azure-tinted spot on Midnight,
soft navy on Pretty (spatial depth).
2. **Body gradient** — frosted white at the top fading through the
   glass tints to a deep tint at the foot (light through thickness).
3. **Diagonal sheen** — a soft light fall across the pane, clipped to
   the squircle.
4. **Specular rim** — a catch-light stroke along the top edge fading
   downward, plus a gradient rim border (bright top → faint bottom).
5. **Foot shade** — the pane's base darkens slightly, like glass
   seen edge-on.

Controls add **gel press**: a jelly-spring scale (0.90–0.985 by
control size) on press via `gelScale`, echoing the way liquid glass
bulges under touch in native implementations [4].

## The Dock: a pill, not a squircle

The bottom bar is a floating stadium capsule (full-round ends), after
the current reference implementations — Kyant's Backdrop sample
tab bar [5] and LiquidDock [8], which adds drag-across switching and
a press-lens lift on top of Backdrop:

- The **selection pill is itself glass**, sprung between tabs with a
  damped spring (0.72 / 420) that overshoots a touch, like the real
  thing; its fill is the `dockSelected*` gradient (white→ice on
  Midnight, burgundy→navy on Pretty).
- **Drag horizontally** across the bar and the pill follows the
  finger (an `Animatable` in tab units); crossing a tab centre
  switches page with a haptic tick.
- While pressed/dragging the whole bar swells slightly, the pill
  **lifts** (scale 1.05, jelly spring), and a soft highlight tracks
  the fingertip (`drawBehind` radial).
- Icon and label ink/scale interpolate with closeness to the pill,
  so the transition is continuous, not stepped. Tabs keep
  `Role.Tab` + selected semantics and an onClick action.

## Why not a library?

Researched options (June 2025 → now):

- **Kyant0/AndroidLiquidGlass** ("Backdrop", Maven Central
  `io.github.kyant0:backdrop`, ~5.2k★ — the most popular liquid-glass
  implementation) [5] — mature, but current releases (2.0.x) are
  built against Kotlin 2.4 than this project's Kotlin 2.0.21
  toolchain; adopting it risks metadata incompatibilities. Its
  sample tab bar [5] and **allenyelger-hash/LiquidDock** [8] (a
  Backdrop-built dock with drag switching) are the interaction
  reference for YAL's Dock. The popular animated-tab-bar libraries
  **canopas/compose-animated-navigationbar** and
  **exyte/AndroidAnimatedNavigationBar** [9][10] cover indicator
  animation only — no glass material — so there was nothing to gain
  by depending on them over the in-house pill.
- **Abdullajon1881/LiquidGlass** [6] — full AGSL refraction, but not
  yet published to Maven Central (local publish only).
- **stoyan-vuchev/squircle-shape** [7] — the reference squircle
  implementation pattern (superellipse sampling into `Shape`), which
  the in-repo `SquircleShape` follows.

Decision: build the material in-house. The faux-glass layering above
needs no RenderEffect/shader pipeline, works identically on every
minSdk 31 device, adds zero dependencies, and keeps the build
reproducible offline of Maven Central. If a future toolchain bump
lands Backdrop cleanly, the tokens in `Palette` are the seam where
real refraction would slot in.

## Tokens (`ui/theme/Theme.kt` → `Palette`)

| Token | Role |
| --- | --- |
| `glassTop` / `glassBottom` / `glassStrong` | frozen-glass fills |
| `glassSheen` | diagonal light across a pane |
| `glassDeep` | deep tint at the foot of a pane |
| `glassRim` | bright top rim of borders |
| `specularTop` | catch-light along top edges |
| `selectedPill` | legacy bright capsule colour |
| `accent` / `accentSecondary` | primary action accent (mint/azure → burgundy/navy) |
| `dockSelectedStart` / `dockSelectedEnd` / `onDockSelected` | Dock pill gradient + its ink |
| `actionStart` / `actionEnd` / `onAccent` | primary button gradient + its ink |
| `pageTop` / `pageBottom` | page background gradient |
| `fillSoft` / `fillFaint` / `strokeSoft` / `hairline` | unselected control fills, borders |
| `shadowAmbient` / `shadowSpot` / `footShade` | glass shadow + foot |

Legibility rule: text never sits on clear glass over busy content —
panes carry the deep tint and shadow, and the aurora behind them is
dark by construction.

[1]: https://developer.apple.com/videos/play/wwdc2025/219/
[2]: https://www.apple.com/newsroom/2025/06/apple-introduces-a-delightful-and-elegant-new-software-design/
[3]: https://developer.apple.com/videos/play/wwdc2025/356/
[4]: https://github.com/Abdullajon1881/LiquidGlass
[5]: https://github.com/Kyant0/AndroidLiquidGlass
[6]: https://github.com/Abdullajon1881/LiquidGlass
[7]: https://github.com/stoyan-vuchev/squircle-shape
[8]: https://github.com/allenyelger-hash/LiquidDock
[9]: https://github.com/canopas/compose-animated-navigationbar
[10]: https://github.com/exyte/AndroidAnimatedNavigationBar
