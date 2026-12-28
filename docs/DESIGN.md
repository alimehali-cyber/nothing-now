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
motes) so glass always has something to refract visually.

## Corners: continuous (squircle), concentric

Apple uses continuous corners — superellipses where the curve leaves
the straight edge gradually — and concentric radii (inner radius =
outer radius − padding) so nested shapes stay parallel [1][3].
`ui/theme/Squircle.kt` implements this as a `CornerBasedShape`
(superellipse exponent 4), so it works in custom modifiers *and* in
Material3 `Shapes` (dialogs, menus, fields inherit the family).
Capsules (`SquircleCapsule`) are the same shape clamped to half-height.

## The glass material (`Glass.kt` → `Modifier.glass`)

Layers, back to front:

1. **Squircle shadow** — deep, soft, azure-tinted spot (spatial depth).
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

## Why not a library?

Researched options (June 2025 → now):

- **Kyant0/AndroidLiquidGlass** ("Backdrop", Maven Central
  `io.github.kyant0:backdrop`) [5] — mature, but current releases are
  built against newer Kotlin/Compose than this project's Kotlin
  2.0.21 toolchain; adopting it risks metadata incompatibilities.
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
| `selectedPill` | the bright capsule behind the selected tab |
| `mint` / `azure` / `lilac` / `amber` / `coral` | accents (also the aurora lights) |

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
