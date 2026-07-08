# Generic sign and lane artwork

Six original, editable 400 × 666 SVGs with transparent PNG previews. Sign panels are blank. Lane arrows are independent, unassigned glyphs; their filenames describe glyph shape only. The shared canvas aligns coordinates, not sign-to-lane assignments.

Each top-level named group is a selectable component. Panel groups also contain individually named rim, face, and inset-border elements. Gradients remain editable in SVG definitions. `components-review.png` uses a checkerboard solely to show transparency.

## Pixel bounds

Bounds include every nonzero-alpha rendered pixel, including outlines and depth. Rectangles use **[left, top, right, bottom)**; right and bottom are exclusive. The SVG viewBox origin is the top-left. These are artwork bounds, not package image rectangles. Machine-readable values are in `component-bounds.json`.

| SVG | Component/group | Left | Top | Right | Bottom |
| --- | --- | ---: | ---: | ---: | ---: |
| [overhead-gantry.svg](overhead-gantry.svg) | `whole asset` | 20 | 158 | 380 | 504 |
| [overhead-gantry.svg](overhead-gantry.svg) | `support-posts` | 20 | 168 | 380 | 504 |
| [overhead-gantry.svg](overhead-gantry.svg) | `crossbeam` | 22 | 158 | 378 | 184 |
| [overhead-gantry.svg](overhead-gantry.svg) | `panel-hangers` | 92 | 177 | 308 | 209 |
| [overhead-gantry.svg](overhead-gantry.svg) | `left-blank-panel` | 53 | 197 | 193 | 295 |
| [overhead-gantry.svg](overhead-gantry.svg) | `right-blank-panel` | 207 | 197 | 347 | 295 |
| [roadside-sign.svg](roadside-sign.svg) | `whole asset` | 82 | 173 | 318 | 506 |
| [roadside-sign.svg](roadside-sign.svg) | `support-posts` | 135 | 247 | 265 | 506 |
| [roadside-sign.svg](roadside-sign.svg) | `blank-panel` | 82 | 173 | 318 | 297 |
| [blank-panel.svg](blank-panel.svg) | `whole asset` | 49 | 179 | 351 | 323 |
| [blank-panel.svg](blank-panel.svg) | `blank-panel` | 49 | 179 | 351 | 323 |
| [lane-arrow-straight.svg](lane-arrow-straight.svg) | `whole asset` | 156 | 309 | 244 | 499 |
| [lane-arrow-straight.svg](lane-arrow-straight.svg) | `glyph-depth` | 156 | 312 | 244 | 499 |
| [lane-arrow-straight.svg](lane-arrow-straight.svg) | `lane-arrow` | 156 | 309 | 244 | 496 |
| [lane-arrow-left.svg](lane-arrow-left.svg) | `whole asset` | 77 | 310 | 217 | 499 |
| [lane-arrow-left.svg](lane-arrow-left.svg) | `glyph-depth` | 77 | 313 | 217 | 499 |
| [lane-arrow-left.svg](lane-arrow-left.svg) | `lane-arrow` | 77 | 310 | 217 | 496 |
| [lane-arrow-right.svg](lane-arrow-right.svg) | `whole asset` | 183 | 310 | 323 | 499 |
| [lane-arrow-right.svg](lane-arrow-right.svg) | `glyph-depth` | 183 | 313 | 323 | 499 |
| [lane-arrow-right.svg](lane-arrow-right.svg) | `lane-arrow` | 183 | 310 | 323 | 496 |

## Packaging boundary

These illustrations are source artwork only. Actual `sar_image.pkg` records require image rectangles and labels, along with independently established selection, placement and lane semantics. The measured bounds here do not define those records or establish a working sign display. No destinations, route shields, lane assignments, or package records have been invented.
