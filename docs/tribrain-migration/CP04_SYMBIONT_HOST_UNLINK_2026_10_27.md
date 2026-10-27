# CP04 — reef symbiont host unlink independent of biomass credit (2026-10-27)

**Status:** targeted source checkpoint. Compilation and live GameTests remain required.

Before this correction, `ReefSymbiontEntity.remove` only cleared the host's `symbiontId` inside the guard for detritus payment. A destroyed population that had already been mass-credited, or had moved outside the current Anchor volume, could leave a host's live reference pointing to a removed entity. Participant cleanup was also inside the detritus guard.

For destructive removals, the host link is now cleared if and only if the loaded host still points to this exact UUID, regardless of whether detritus can be credited. Anchor participant cleanup is likewise independent. Mass credit remains conditional on `!credited` and physical position inside the Anchor, conserving the original one-payment rule. Chunk unloading is unchanged: no host detachment when `reason.shouldDestroy()` is false.

**Required verification:** compile; unload/reload still-associated host; permanent removal after prior mass credit; removal outside Anchor; different symbiont taking the same host slot; no duplicate detritus or host-linked photosynthate; full integration controls. No claim that unloaded-host stale references are globally resolved.

**Source base:** `784971143f3eb8df4d99972f72bdaec8c83ed8fd`. Do not mark this as a passing runtime result until its exact commit is validated.
