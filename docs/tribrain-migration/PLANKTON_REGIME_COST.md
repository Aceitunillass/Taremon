# Regime cost and physiological differential

Minimal plankton regime proposals are immutable shared templates. The physiological predicate partition is assessed cheaply on each update; arbitration is reused only while the allowed partition, morph and actual activity still match. It holds no environment/target memory and has constant values, so no stale contextual data is reused. External public activity changes invalidate reuse by the activity check. Genetic destination arbitration remains separate and contextual.

A CI job marked [perf] runs one real aggregate-kernel day on baseline 6b8b5e and candidate on the same runner, preserves both JSON reports and compares eight biological totals/coverage fields with strict numerical tolerances. It measures kernel wall time only, not live TPS/client FPS; one sample is not a general performance guarantee. Results pending.
