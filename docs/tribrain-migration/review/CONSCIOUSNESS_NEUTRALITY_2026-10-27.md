# External technical review: neutral subconscious scoring (2026-10-27)

## Scope and source
- Review originally prepared from exact migration snapshot `bd549f01d54b7918a8a7f65b3bf3078b8ca27403`.
- `ActionArbiter.resolve` merges instinctive/deliberative base values with signed subconscious bias.
- Production change affects **negotiable utility scores**, not feasibility, physiology, critical emergency priority, genetics or memory storage.

## Reproducible pre-change issue
With instinctiveValue=deliberativeValue=0.80 and subconsciousValue=0.00:
- C=0.00 -> (0.65+0.20)*0.80 = **0.68**
- C=0.50 -> (0.425+0.35)*0.80 = **0.62**
- C=1.00 -> (0.20+0.50)*0.80 = **0.56**

Because the subconscious is encoded as a **signed delta** (neutral = 0), reserving unused subconscious weight depresses absolute action utility. A fixed startThreshold can therefore change the action's eligibility solely because of C, despite identical instinct and deliberation and no learned modulation.

This is a **design correction proposal**, not a proof that every pre-change behavior was invalid. If passive-score reduction was intentionally desired, the design contract must explicitly document and test it.

## Proposed normalization (integrated into the live tricerebro branch; validation pending)
`active = wInstinct + wDeliberative`
`base = active > 0 ? (wInstinct*instinct + wDeliberative*deliberation) / active : 0`
`score = clamp01(base + wSubconscious * signedMemory)`

Consequences:
1. If instinct and deliberation agree and memory is neutral, the final score equals the agreed score, irrespective of C.
2. If they disagree, C still controls the **relative influence** of the two active estimates.
3. Learned positive and negative biases still scale with the full subconscious weight, which doubles from .15 at C=0 to .30 at C=1.
4. Physical gates and critical interrupts are unaffected by this change.
5. Extreme configurable curves with no active instinct/deliberation return 0 instead of NaN.

## Regression tests added/updated
- `ActionArbiterTest.neutralSubconsciousDoesNotDepressTheSameObjectiveValueAsConsciousnessChanges`.
- `ActionArbiterTest.memoryStillModulatesBothSignsAndIncreasesWithConsciousness`.
- `TribrainRegistryIntegrationTest.actualRegistryUsesFixedProfileAndAllThreeValuesInsteadOfLegacySelection`: asserts normalized score including clamping.

## Required validation before adoption
```bash
./gradlew --no-daemon -PwithPsychology architectureCheck :anchorlib-biology:test \
  --tests 'com.taremon.anchorlib.biology.ai.ActionArbiterTest' \
  --tests 'com.taremon.anchorlib.biology.ai.TribrainRegistryIntegrationTest'
./gradlew --no-daemon -PwithPsychology test
```
Run the full isolated GameTest regression suite with the **same seed and actual TPS** on both revisions, compare failing **names and reasons**, and do not weaken assertions. Use the existing migration CI procedure. This direct integration has **not** been compiled or performance-benchmarked by this reviewer; do not publish a release or merge into `main` based on code inspection alone.

## Additional technical audit findings (not fixed here)
- All 44 `BrainProfiles` currently use provisional consciousness 0.50; no species-specific calibration is demonstrated.
- `TribrainDecision` still constructs a `BrainPipeline` and captures several candidate arrays/maps each decision. Measure allocations and compare before attempting a low-level optimization.
- `TribrainDecision` derives instinctive previews and deliberative evaluations from overlapping legacy inputs. Verify cognitive independence and avoid treating two correlated scores as two independent sensors.
- Recent CI reports have numerous failed integration cases and later HEAD commits lack full matched validation. Avoid claiming migration completion or better FPS.
- Dream/sleep reevaluation is a separate proposed feature, not provided by this PR.
- The production migration branch is actively changing; rebase/re-review this patch against a stable latest checkpoint prior to merge.

## Safety/ownership
This patch is committed directly to `work/tribrain-global-ai` at the user's request. Work remains owner of migration and its checkpoints. Do not merge the branch into `main` until validation, and do not treat the old review PR as an independent change to apply.
