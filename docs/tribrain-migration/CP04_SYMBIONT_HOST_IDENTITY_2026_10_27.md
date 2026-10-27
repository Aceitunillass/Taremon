# CP04 — symmetric reef host association on loaded ticks (2026-10-27)

**Status:** source-only candidate. No local GameTests or performance measurements.

A symbiont whose saved `host` UUID resolved to any live `ReefEchinodermEntity` was following that reef even if the reef had already replaced its occupant, or belonged to a different Anchor. This allowed contradictory one-way host relationships, prevented free-population coalescence, and could leave the stale cohort following a host that could not receive its photosynthate.

The hosted tick now requires the reverse `reef.symbiontId` to match the current symbiont UUID and the current `ecosystemId` to match the reef's Anchor. If a **loaded** reef fails these identity gates, the symbiont returns to the free aggregate route. The existing unloaded-host waiting behavior is preserved: `l.getEntity(host) == null` still defers rather than assuming the host was destroyed. No synthetic biomass or contact transaction is created.

**Required validation:** correct persisted host loads in either entity load order; temporarily unloaded live host; replaced occupant; reef death or migration to another Anchor; post-detachment coalescence, host photosynthate transfer and exclusive host slots; full 20-TPS/GameTest controls. Combined with the preceding host-unlink fix, these are not a proof of cross-chunk atomicity.

Source base: `0f896eccb0972cb9abe5c61cd173560b9e019f67`.
