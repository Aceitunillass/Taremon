# CP04 — symbiont lifecycle/authority completion candidate (2026-10-27)

**Status:** code-only migration checkpoint; CI and GameTests required. No claim of complete migration or resolved historical regression. This follows `334c889` and `bdbc766`.

## Changed behavior in ReefSymbiontEntity

1. **Single execution owner for every accepted activity:** `PHOTOSYNTHESIZE`, `RESPIRATORY_REST`, and `SYMBIOSIS` now pulse the same `AnimalBehavior`/`AnimalBrain` lifecycle. Continuous photo/respiratory flux stays paid only by the existing `ReefSymbiosis.state.advance` (the callback is no-op for noncontact actions). There is no invented on-success energy, growth or learning event.
2. **Discrete symbiosis contact:** the guarded motor alone calls `contact.acquire`. It rechecks actual life, settlement, free slot, Anchor ID and overlap. Actual host UUID must match the typed committed target to consider the action completed.
3. **No competing locomotion during contact:** accepted `SYMBIOSIS` clears the prior local-route waypoint, suppresses active swim pursuit while contact owns the motor (passive drift remains), and does not launch a new local search concurrently. Hosted cohorts clear free-swimming goals; detachment cannot resurrect old navigation.
4. **Inspector consistency:** the displayed `NormalizedUtility.Decision.chosen` now reflects the candidate that survived `IntentRegistry.execute` preflight / bounded fallback, not an initial offer that proved stale.

## Mandatory focused validation for Work

- Compile `taremon-shores` and run normal unit suite. Last code CI at `b82aff2` passed standard + native graphics jobs but still had **37 failed of 632** GameTests; do not mask or attribute them without a matched baseline.
- Free/hosted transition, save/reload with stale target, exhausted/hosted colony, free host suddenly unavailable, dual symbionts competing for one host, unloading target during contact and entity death.
- Live `PHOTOSYNTHESIZE` and `RESPIRATORY_REST` stay continuously running in lifecycle, not marked as success by the no-op callback; real photosynthate transfer and mass conservation unchanged.
- Assert a new simultaneous route is **not** started during SYMBIOSIS. Do not prevent passive drift or invent a local waypoint when conditions are unknown. Before new contact, old destination must not resume.
- Check no extra `BiologyExtensions.event` or `AdaptiveExperience` reward is generated merely by lifecycle progress, and check inspect fields represent actual accepted action.
- Run full GameTest and representative long-run performance. Verify the original static `BrainProfiles` remain canonical and reference 3×3×3 cells. Do not merge to main until verified.

## Scope

This closes several execution-owner gaps for the symbiont only. Every lifecycle route, scene owner, support entity and emergency body action still needs runtime verification before declaring 100%. The unrelated dreaming/sleep feature remains outside this migration.
