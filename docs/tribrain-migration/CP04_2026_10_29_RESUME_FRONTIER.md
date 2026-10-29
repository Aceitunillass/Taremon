# CP04 — 29 October 2026: bounded structural Resume frontier (candidate)

Branch: `work/tribrain-global-ai`. Parent: `db25bcb97272710071a0e3f974651823f234aee3`. This is not a migration-completion certificate.

Exact `db25bcb9` CI run 40787962344: 630/640 full GameTests passed, 10 failed; focused 19/25 and real-time 13/14. The blue-ice test still has a real cold source but a paused clock. Environmental source queues include newly materialized, never-observed cells.

The previous structural gate required revalidating every dirty input, including cells without a prior observation. `SpatialEcosystem.Inputs.scanned` now distinguishes a successful physical 3x3x3 scan from an unobserved input. `MarineEnvironment.prepareStructure` similarly waits for dirty *known* samples, not first-time samples. Never-observed cells remain queued for normal budgeted scanning; already-observed dirty cells must still revalidate before Resume. A new GameTest exercises both sides using the actual scan budget and a real terrain invalidation.

The strict blue-ice cooling assertion, optical/surface readiness, material conservation, genetics, physics, clock and environmental coefficients, NBT and voxel scale remain unchanged. Exact-source compilation and GameTests are pending; do not count this as a verified fix until CI passes. External supplied-world QA is still absent. No main merge or final JAR.
