# CP04 — partner identity revalidation without a second entity search (2026-10-27)

Follow-up to `1a3c2d50` on `work/tribrain-global-ai`. The first barnacle candidate version re-ran the entire `mate(e,l)` search at motor time and compared its first match by identity. That would reject the original still-eligible mate if another candidate appeared earlier in the search iteration; it also duplicated the bounded entity search.

`eligibleMate(e,mate)` is now the common planning/motor predicate. Initial discovery still scans the old 1.5-inflated body box and retains the UUID ordering and species/adult/visibility rules. The motor revalidates **only the exact originally selected partner**, including live/not removed, same world, current bounding-box contact, life stage, and visibility. An independently eligible new neighbor does not displace the authorized donor. Reserve and pregnancy gates remain unchanged. No new AI selector or genetic substitutions.

**Status:** implementation checkpoint awaiting compilation and GameTests at this exact SHA. Recommended focused controls: different mate added between planning and execution; original moving out of range or dying; partner unloading; fertility and donor UUID continuity; no repeated reserved-mass payments. No FPS benchmark claim.

Source parent `1a3c2d50021cf055338b2b797ddd9c17e787d16a`.
