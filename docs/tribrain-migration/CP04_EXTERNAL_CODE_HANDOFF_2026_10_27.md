# CP04 — external code-completion handoff (27 October 2026)

This document is a **source-only checkpoint**, not a successful validation receipt. Work is responsible for compilation, behavior fixes and matched CI/GameTest runs on `work/tribrain-global-ai`. No code here has been merged into `main`.

## Current source edits in this collaboration

- `8699b638`: `ActionArbiter` neutral-absent-memory normalization and cross-`Consciousness` unit assertions. **Canonical user decision confirmed 2026-10-27:** the signed-delta subconscious with normalized active instinct/deliberation base is preferred. `AI_ARCHITECTURE.md` and `ARBITRATION_INTEGRATION.md` now adopt it as authoritative. The old direct weighted sum is superseded, not numerically equivalent. Validate the corresponding tests and any impact on behavior thresholds before release.
- `334c889c`: reef symbiont host contact runs only inside `AnimalBehavior.pulse` and its existing `ActionExecution` lifecycle; actual host-link completion; six-neighbor loaded reef routes chosen by the shared minimal arbiter instead of an independent local best-value algorithm.
- `bdbc766a`: symbiont proposal acceptance uses `IntentRegistry.execute` with exact-host and same-Anchor preflight, retaining alternate permitted choices.

## Functional source coverage, with limits

| Owner | Current code route | Status |
| --- | --- | --- |
| 33 individual animal technical body routes | `IntentRegistry / TribrainDecision / ActionArbiter / AnimalBrain` | Connected by CP03c; not exhaustive by stage or external damage/scene path |
| Phyto/zoo plankton aggregated biomass | `SpatialEcosystem` -> `PlanktonBehavior.decideMigration`; `PlanktonBehavior.select` -> `BrainPipeline.minimal` | Connected in CP04; no per-particle agent |
| Reef symbiont cohorts and physio | `PopulationGenetics.choose` -> `PopulationDecision / BrainPipeline` | Connected in CP04; external physical contact/local route now through shared contracts |
| Seven algal producer morphs | flux- and environment-derived activity, no independent deliberative selection | Explicit passive physical adaptation, **not** artificial per-cell AI |
| Branching coral prototype | support/flux-based sessile physiology | Treat as passive until genuinely authored choices exist |
| Eggs, larval brood representation, nests, shells, carcasses | parental/host-owned physiology and passive physical lifecycle | No-op decision owners; adding free agents would duplicate authority |

These statements describe **visible owner contracts**. They are not assertions that all life stages, all action payloads or all stress/reload conditions passed tests.

## Specific Work tasks before claiming 100%

1. Compile this exact branch HEAD and resolve all source errors without changing biology/physics.
2. Reconcile legacy direct event/scene/controller sites in `FlightBody`, `ArticulatedBody`, `MetabolicBody`, `ModularBody`, `PorousBody` and `ReefSymbiontEntity`; distinguish immediate **physical facts** (damage, gravity, finite resource payment) from decision authority. Do not route physical physics through a new competing selector.
3. Test symbiont adult/free-host/host-loss/scope/reload states and insist the same physical contact is not paid twice; verify free navigation and photosynthate conservation with matching baseline.
4. Confirm conditional resume/preflight/suspension, stale-commit rejection, monotonic time, multi-actor committed/detached transactions, compatible NBT migration and balanced materials.
5. Reconcile full integration failures against the **same** fixture version and TPS, preserving old assertions. A passing unit suite does not certify ecology.
6. Run stress benchmarks and compare CPU/GC/TPS/FPS with controlled environment; no unmeasured speedup claims.
7. Refresh `AI_COVERAGE.csv`, `STATUS.json`, and `CHECKPOINTS.md` **after** those checks. Current catalog rows for aggregates/sessiles are historical and still say `NOT_MIGRATED`; do not update them to `VALIDATED` based solely on code inspection.

## Remaining risks / non-goals

- `BrainProfile` type presets remain uniformly provisional `Consciousness=0.50`.
- `DreamConsolidator` and sleep-dream replay are a later design extension, not in the baseline migration scope.
- Existing matched full suite had dozens of failures before this code; no regression-free claim here.
- If collaboration continues directly on the same branch, always fetch the latest head and commit with a fast-forward lease; simultaneous Work pushes must not be overwritten.

**No "100% complete" claim until the above audits demonstrate every decision route is covered and the compilation/integration constraints are met.**
