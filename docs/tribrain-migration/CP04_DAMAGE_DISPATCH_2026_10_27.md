# CP04 — acute damage event: one motor dispatch per callback

Candidate correction to `MetabolicBody.hurt`, applied only to the server-side real damage callback.

**Before:** after shared `choose(a)`, `runBehavior(a,0)` could execute a normal motor, followed by `reactToAttack(a)` if the accepted action was `REST`, `RECOVER`, or `INSPECT`. That could select another commitment and pulse a second motor **within the same physical damage callback**.

**Now:** the post-choice emergency/local refuge fallback is selected **before** any motor pulse. Either `reactToAttack` owns the physical response for the passive/recovery case, **or** the regular `runBehavior(a,0)` executes the accepted action. No second motor is dispatched by this callback.

No changes to physical damage, biology rates, emergency eligibility, target search, substrate gates, movement speeds, or the prior emergency fallback route. The periodic scheduler and independent ongoing coordinated-scene event checks are not modified.

**Required tests:** immediate attack during rest/recovery/inspection, urgent hagfish burial with missing environmental cache, normal FLEE response, route failure fallback, attack during scene, active follow-up server tick and destination validity. Compare GameTests with a same-code fixture baseline. Do not claim all acute event routes migrated based on this targeted control.

Source checkpoint only; Work still owns full Gradle/Gametest/physics verification.
