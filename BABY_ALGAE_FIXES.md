# Taremon Shores 0.7.9.7 OPT — Baby / algae fix

Base: exact previously delivered Taremon_0.7.9.7_OPT_CRITICAL_SOURCE.zip.
Build identification: 0.7.9.7-OPT-BABY-ALGAE-20261023.
Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21.

## Changes

### Transparent juvenile state isolation

GeckoLib shares mutable baked bones between individuals. The custom juvenile pose previously assigned rotations and only Y offsets to a finite list of bones; it did not reset residual X/Z offsets, scales, or visibility of other bones. Scene transforms and visibility could remain in that shared object. Transparent juvenile poses now restore each registered bone's authored transformation and `neverRender` flag before applying the current individual's pose. Child hiding is cleared before the individual's deliberate retraction is applied. This uses the existing bone collection and initial snapshots, without a per-entity mesh/cache or geometry changes.

The existing rest and complete shelter-retraction poses (including their eye hiding) are preserved. Startle geometry, animation clocks, textures, physics and decisions are unchanged. The correction isolates the pose for each individual instead of changing the intended rest presentation.

This addresses two concrete state/eye issues. The exact reported attack-triggered, multi-individual flicker has not yet been reproduced in an interactive Minecraft client; that remains a validation limitation, not a claim of complete visual reproduction.

### Algal propagule release

The parent always tried one point 1.3 blocks from the attachment face. Clearance tested empty travel space, not immersion; a cell containing any water was insufficient to distinguish water from air at the release point. In shallow water that original point can be above the surface, or blocked while usable water exists near the holdfast.

Release now checks all eight corners of the existing half-block larval reservation against locally surveyed water masks. It preserves the original point whenever valid, otherwise tries four nearer points on the same attachment normal. The search has at most five candidates; unloaded/out-of-anchor/blocked points fail. Failure does not debit mass, energy or reproduction progress. Coral planulae use the same water-dependent release mechanism; valid original sites remain unchanged.

No fertility multiplier, maturity threshold, growth rate, genome rule, save schema, larval artwork or population removal was introduced. The ordinary day/night diagnostic reached reproductive readiness for all seven algal morphs with explicit, controlled resource boundaries. That diagnostic is not a replay of the user's ecosystem.

## Validation

- Regression: shared baked snail bones recover authored offsets/scales/rotations and visibility over 120 alternating resets; authored velar angles retained.
- Regression: startle/recovery expose larval eyes; deliberate rest/retraction retained.
- Regression: six attachment directions choose a valid nearby release site in shallow water; a valid original point is unchanged; search remains bounded when obstructed.
- Physiological diagnostic: all seven algal morphs reach maturity/readiness across day/night cycles without changing rates. Boundary: replenished mineral stock and oxygen; not an enclosed-world balance benchmark.
- Actual NeoForge GameTest: a real alga on real rock in a one-block-deep pool releases a submerged propagule; mass debit, visible network descriptor and save/reload identity verified. Synthetic isolated test world only.
- General build/tests and EGL graphics: see TEST_RESULTS.md in the delivery for executed results.
- Pending: interactive hit/recovery of several baby sea snails (including glowing outlines, resource reload, resource packs), and full reproduction/settlement replay in the user's current save. No user save was supplied/materialized or modified in this task.

Install the five JARs from the JARS archive, replacing the matching earlier module JARs. GeckoLib remains an external dependency and is not bundled.
