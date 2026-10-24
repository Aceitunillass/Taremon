# Taremon Shores 0.7.0 prerelease — Field guide and movement

Minecraft 1.21.1 · NeoForge 21.1.249 · Java 21

This release adds a native field guide to the existing observation workspace. Open **Field guide** from the Anchor or an individual inspector. In **Biology**, click the organism header, a food sprite or an ecological term to follow its reference entry. The guide offers search, back/forward navigation, linked life stages, habitat envelopes, conditional food relationships and phenotype discoveries.

Highlighted terms open tooltips. Hold the pointer over a link/window for **2.5 seconds** to pin it; the indicator fills while waiting. A pinned window's links can open further windows, up to eight levels. The chain remains while the pointer explores a descendant. Escape dismisses the deepest window first. Reading reference pages never reveals undiscovered phenotypes.

## Reference data and discovery

- 40 base morph entries and 37 young representations, with exact **32×32 RGBA** sprites and one nearest-filtered atlas. Sprites are rasterized from production geometry/UV/textures, including grown shells and procedural vegetation. The hermit uses the actual current phenotype-A model, not its retired template. No animal models or existing textures are edited.
- All phenotypes share their morph's base sprite. Unknown variants appear as black silhouettes. A phenotype is recorded only from a validated nearby observation; browsing and habitat queries do not unlock it. Discoveries persist per player and world.
- Habitat bands come from the existing solver's reference profiles, in °C, PSU and actual water-column metres. They are broad **game envelopes**, not experimentally measured lethal limits. Oxygen remains a normalized 0–1 resource.
- Resource diets reuse `LocalFeeding` and its stage-specific plans. Conditional physical-prey relationships are reference links, not guaranteed meals or observed kills. Access, size, stage, hunger and actual encounters still matter.
- The **Habitat field guide** option in Spatial overlays displays a translucent HUD strip for a nearby sampled cell while holding the fauna inspector. It displays up to twelve positive reference fits. It does not draw a sprite into every world cell. Results distinguish reference fit from presence or guaranteed navigation/body clearance; a neutral baseline genome is used. Missing cached data remains unavailable rather than creating cells.

## Controls and contact

Anchor boundary, Spatial overlays, population inspector and allele selection use the observation workspace's shared controls. Spatial controls scroll on smaller windows. Normal mobile creatures and corpses no longer inject vanilla passive body-push impulses. Explicit vector forces, damage knockback, fluid movement, attachment, terrain collision and skeleton spacing retain their own paths. Sessile organisms remain physical obstacles; mobile medusae retain pickability and soft local separation.

## Movement correction

- Sponge propagule interpolation now exposes all pending position and rotation targets. Rotation updates can no longer substitute an unfinished interpolated position for the destination.
- Sponge tracking uses a one-tick interval; stationary colonies do not acquire artificial motion. Medusae and anemone larvae keep their existing per-tick movement path.
- Free swimmers can plan a bounded two-leg ascent and crossing over a short submerged block ledge. Each leg checks loaded water and solid-body clearance; the model is never teleported through a block. Legacy block overlap can be recovered through the existing local clearance routine.
- Ray reference propulsion increases from 0.027 to 0.045 blocks per simulation tick. Medusa pulse coefficient increases from 0.012 to 0.022. Planula propulsion retains its small larval coefficient; actual current advection remains separate. These are gameplay calibrations, not universal biological speeds.
- Soft cnidarian separation is reduced so that it does not overwhelm propulsion. It remains bounded and does not create passive collision impulses.
- Rest still suppresses active propulsion; this release does not add a blanket rule that freezes resting organisms against currents.

## Cost and compatibility

No new runtime libraries, image-generation dependency or generative AI. Articles are requested on demand, client cache is limited to 128 entries, hover windows to eight levels, requests to eight per player per second, visible nearby entity observations to 32 candidates per second, and habitat results to twelve entries. The ledge search considers at most 24 local block boxes, a rise at most 1.25 blocks and a crossing at most four blocks. There are no global fauna scans or population culling rules.

A new optional world SavedData record stores discoveries; existing worlds need no conversion or mass reset. Existing animal art, species identities, genomes, feeding plans and reproduction are retained. Original world data is never used as the client's writable QA directory.

Validation evidence is under `docs/validation/0.7.0`. Final counts and client observations are recorded there; unvalidated claims are not inferred from successful compilation. Client captures on a software renderer are visual/interaction checks, not a performance benchmark for the player's computer.
