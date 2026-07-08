# Junction artwork prompts

These are editable source assets. The card's junction renderer reads PNGs from
`Data/junction/junction_image.pkg` and `Data/junction/sar_image.pkg`; placing
SVGs in this directory does not make them available to the renderer. Packaging,
record names, scene selection and junction-specific road geometry still need to
be generated and tested.

Use the approved daytime sky and right-exit scene in this directory as style
references. Every drawing must be original. Export a PNG preview and a composite
with the appropriate sky beside each SVG, and check lane connectivity at 400 ×
480 pixels. The existing right-exit source is a starting point, not a universal
depiction of every real exit.

## Night sky

> Create `sky/night-sky.svg`: an original editable 400 × 480 SVG, opaque and
> full-bleed, for the background of a nighttime junction view. Match the
> composition of `sky/day-sky.svg` and the subdued, softly shaded early-2010s
> automotive navigation style. Use a dark blue sky with a gentle horizon glow
> and restrained cloud detail. Keep contrast sufficient for a dark roadway in
> front of it. Include no roads, signs, buildings, text, logos or celestial
> features that would distract from guidance. Render a PNG preview.

## Additional daytime scenes

For each prompt below, create a separate original, editable SVG with a 400 ×
480 canvas and transparent sky. Use `scenes/day/right-exit.svg` as the visual and
perspective reference. Show a continuous drivable approach, correct lane
markings and barriers, and an unambiguous split. Keep the road arrangement
generic, without text, route arrows, logos or location-specific signs. Name
groups for road, markings, terrain and barriers. Composite over the daytime
sky for review.

> Create `scenes/day/left-exit.svg`: a highway approach where the leftmost lane
> separates into an exit ahead and the main highway continues on the right.
> The gore opens beyond the split, and the ramp remains connected to the
> approaching lane.

> Create `scenes/day/fork.svg`: a highway approach dividing ahead into two
> substantial branches, with a clear gore and continuous lanes leading into
> each branch. Avoid implying that either branch is merely a shoulder.

> Create `scenes/day/keep-right.svg`: a highway with through lanes continuing
> ahead and a right branch, using geometry suited to guidance that follows the
> right-hand roadway. Keep the lanes distinct enough for a separate route arrow
> to indicate the maneuver.

> Create `scenes/day/keep-left.svg`: a highway with through lanes continuing
> ahead and a left branch, using geometry suited to guidance that follows the
> left-hand roadway. Keep the lanes distinct enough for a separate route arrow
> to indicate the maneuver.

These are a starter set of layouts, not a complete catalog of real-world
interchanges. The selected scene must match the actual lane topology; do not
use an approximate scene when it would mislead a driver.

## Nighttime scenes

> For each approved daytime scene in `scenes/day/`, create a matching SVG in
> `scenes/night/` with the same filename, 400 × 480 canvas, transparent sky,
> road geometry and layer structure. Recolor for nighttime: dark asphalt and
> terrain, restrained ambient light and clearly visible lane markings and
> guardrails, in the same early-2010s navigation style. Do not add headlights,
> vehicles, text, signs or route arrows. Preview each scene over
> `sky/night-sky.svg`. Keep each day/night pair geometrically aligned so the
> same route overlay can be used with both.

## Route-arrow overlays

> For every approved scene and applicable direction of travel, create a
> separate editable 400 × 480 transparent SVG in `arrows/`, named for the
> scene and selected branch, such as `arrows/right-exit-take-exit.svg` and
> `arrows/right-exit-continue.svg`. Draw a bright green, dimensional guidance
> arrow on the road surface, with perspective, thickness and contrast inspired
> by early-2010s navigation displays. Its tail starts at the bottom of the
> image and its arrowhead follows the selected lane through the split. Keep all
> visible arrow pixels below y=180: the observed compositor skips the first
> 180 rows. The arrow must remain within the selected drivable lane and must
> not cross the gore or barrier. Export transparent PNG previews and composites
> against both matching day and night scenes. Create separate arrows for each
> supported direction; do not assume one arrow fits different road geometry.

## Optional sign-and-lane artwork

> Create original, editable sign-and-lane illustration components in `sar/`
> for a generic highway junction, using a 400 × 666 canvas and the same
> navigation-era visual language. Keep sign panels, support structures, lane
> arrows and other separately selectable elements in named groups. Use blank
> panels and placeholders rather than inventing destination names, shields or
> lane assignments. Provide transparent PNG previews and document the pixel
> bounds of each component. The actual `sar_image.pkg` records also require
> image rectangles and labels; artwork alone does not establish their semantics
> or make a working sign display.
