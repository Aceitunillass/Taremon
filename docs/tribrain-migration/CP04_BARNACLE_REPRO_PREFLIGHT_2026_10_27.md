# CP04 — barnacle reproductive motor viability before payment (2026-10-27)

**State:** source checkpoint only. Exact-revision normal tests, graphics, GameTests and long-run resource accounting are required. This change remains on `work/tribrain-global-ai`.

`SettlementFilterFeeding.tick` previously offered `BUD` and `BROADCAST_SPAWN` using cached opportunities. The eventual `AnimalBehavior.pulse` used the original `bud` Runnable or the captured `mate` reference and paid organic reserve without rechecking the world, developmental state or available reserve. A socket, support, host, donor, or budget could have become invalid between candidate discovery and motor execution.

**Fix:** only inside the accepted physical motor, with the originally chosen candidate still selected:

- `BUD` requires an adult and at least `.03` reserve, then queries `bud(e,l,a)` again for a currently available site before running the physical bud and transferring the same `.03` reserve into body mass. If none is available, no bud or payment occurs.
- `BROADCAST_SPAWN` requires adult, not already fertilized, at least `.08` reserve, and `mate(e,l) == mate` to enforce the originally proposed donor identity and its current eligible/visible/range state before reserving `.08` and fertilizing. Unavailable donor yields no new payment.

The existing Utility AI, genetics, mating order, physical socket gates, resource amounts, normal environmental selection and `ActionExecution` are unchanged. There is no additional independent selector. The extra local scan is bounded and only performed on these accepted reproductive actions.

**Focused controls to run:** multi-barnacle contention for a shell socket; vanished support/blocked growth cell; donor death or out-of-range movement; donor identity replacement between offer and motor; reserve exhaustion; pause/resume, load/reload, one-bud-one-payment; verify unchanged successful growth and fertility, and compare against matched baseline tests. This does not make world/UUID/NBT transactions globally atomic.

Source parent: `03df36da874c56b030effc378faa413a81b6f79d`.
