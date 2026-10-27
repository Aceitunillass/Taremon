# CP04 — external route-closing code checkpoint (unvalidated)

**Status:** Production candidate, deliberately **not** marked migration complete. The user asked for direct implementation on `work/tribrain-global-ai`, leaving validation and fixes to Work.

**Starting revision:** `8699b638a46a5880921253d7b42f754bf382b386`.

## Connected in this checkpoint

- ReefSymbiontEntity real `SYMBIOSIS` host attachment enters `AnimalBehavior.pulse` and its existing single `AnimalBrain/ActionExecution` lifecycle; the contacted living host and current Anchor are rechecked at motor time.
- Completion comes from the actual host UUID link, **not** from accepting an intention. Previously attachment executed directly after a separate choice.
- ReefSymbiontEntity local directional route selection uses `BrainPipeline.minimal` / `ActionArbiter` instead of a local independent maximum-value selector; six loaded-water/LOS options at most, preserving the existing strict >.035 physical improvement gate.
- The route is only a steering opportunity for the free population. It does not create an extra actor, per-particle memory, new biomass, physiological effect, rate change, or second environmental grid. Photosynthesis, respiration, growth, and transfer remain under the original measured physiological accounting.

## Required checks by Work

- Run `./gradlew --no-daemon -PwithPsychology architectureCheck :taremon-shores:compileJava` and affected unit tests.
- Inspect `ReefSymbiontEntity` host attachment, host-loss/reload, free-population migration, competition with existing PHOTOSYNTHESIZE/REST modes and actual feeding/transfer conservation. Verify motor does not reenter during scene/host callbacks and does not drop a legitimate accepted contact. Add focused GameTests for both paths.
- Run full suite against pre-change matched control. Do not weaken assertions or modify biological constants.
- Revisit any old `seekLocal` path not covered by ecological need selection and consider how to consolidate concurrent motor authority.
- Review interaction with preceding `8699b638` consciousness-neutral scoring change; both code changes currently **lack** a passing CI report.

## Coverage still unproven

- Not every state of the 44 Morph profiles or auxiliary entity representations is proven. Passive larvae/eggs/nests/shells are not independent decision agents.
- Other direct state/scene transitions, conditional resumption, stale async outcomes and world+NBT atomicity need live tests and audit.
- Old integration failures remain open, client FPS/TPS benchmark and long-run stability are not demonstrated. Do not label `CP07` or 100% complete until reconciled.
- A sleeping/dream-consolidation subsystem was discussed separately and is **not** part of this original migration checkpoint.

**Recovery:** the exact source is in the Git branch; read this document along with `STATUS.json`, `RECOVERY_CURRENT.md`, `KNOWN_LIMITATIONS.md` and CI artifacts. Do not cherry-pick the original review PR again (already integrated directly).
