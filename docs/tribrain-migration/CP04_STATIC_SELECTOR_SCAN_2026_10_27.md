# CP04 code-only selector inventory — 27 Oct 2026

**Source examined:** `modules/taremon-shores/src/main/java/com/taremon/shores` at tree `b037f9b581272ed9d270e5a8d61dc9f` (the `bdbc766a` migration snapshot). A script fetched and inspected **209 Java source blobs** in `biology/`, `ecology/`, `entity/`, `fauna/` and `reef/` smaller than 120 KB, plus manual inspection of the two large individual body classes `ArticulatedBody` and `FlightBody`. This is a bounded static scan, not dynamic action/state validation.

**Patterns searched:** explicit `NormalizedUtility.choose/decide`, `UtilityEngine.select`, `AnimalIntent.choose`, `LocalFeeding.choose`, `PopulationGenetics.choose`, `new ActionArbiter`, `BrainPipeline.minimal` and scoped registry selection.

Findings:
- `biology/LocalFeeding.java` still exposes a legacy standalone `NormalizedUtility.choose` helper at its local feeding API. In inspected individual production body classes, ingestion routes use physical `plan/eat/filterMeals` rather than the helper; **the external compatibility API is not universally proven unused**.
- `biology/PlanktonBehavior.java` uses `ActionArbiter` offers and `BrainPipeline.minimal` for regimes, with contextual population migration separately delegated to `PopulationDecision`.
- `biology/SettlementFilterFeeding.java` delegates to the already scoped `ModularFeeding.intentRegistry`, not a free selector.
- `reef/ReefSymbiontEntity.java` uses `PopulationGenetics.choose(inputs,scope,state,candidates)` (shared `PopulationDecision`) plus the new minimal arbiter for local movement and a shared executor for physical host contact.
- `anchorlib-biology/ai/AnimalIntent.choose` is another library-level legacy convenience selector; existence of that API does **not** prove active Shores agents call it.
- No other direct calls matching these **particular patterns** were found in the 209 inspected files. Direct assignments, novel helper names, callbacks, conditional motor control, lifecycle states, and large/other modules are outside what this scan can exclude.

**Do not claim 100% from this result.** All life stages, the event-to-motor path, multi-owner scenes and physics, e.g. egg/shell transactions, must still be inspected in the actual runtime. Preserve library compatibility unless the caller audit proves a helper truly removable. No game tests, compilation or FPS benchmarks were run by this scan.

**Work acceptance:** search direct legacy call graph in all five modules, identify reachability from real registered game entrypoints, verify no independent behavior selector remains reachable, characterize failures using matching full GameTest controls, and then revise `AI_ENTRYPOINTS.csv`, `AI_COVERAGE.csv` and `STATUS.json`.
