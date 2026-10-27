# CP04 — reef population physical contact preflight

After checkpoint `334c889c`, the symbiont now uses `IntentRegistry.execute` to verify that an accepted `SYMBIOSIS` target is exactly the perceived live, free host in the same Anchor and still in contact range. If stale, the common executor may consider a viable alternate; it must not fake successful symbiosis. The actual `acquire` effect remains exclusively inside `AnimalBehavior.pulse`. The finite paid physiological owner and measured photosynthate accounting remain unchanged.

**Candidate only:** test staged host loss, stale UUID after NBT reload, contact/acquisition exactly once, alternative `PHOTOSYNTHESIZE`/`RESPIRATORY_REST`, and full conservation of biomass and transfers. Full CP04 coverage, CI, seed-matched regressions, and source preservation verification remain necessary. Never report all morphs or lifecycle stages migrated based on this change alone.
