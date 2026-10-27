# Accepted shell exchange fixture

The previous test invoked tickActions at a future time and expected immediate ownership plus EMERGING. Production dispatch starts HERMIT_EXCHANGE; CoordinatedScene owns contact, timed detachment, attachment and final IDLE. This contract predates the migration.

The fixture now invokes the same dispatch, asserts no premature transfer, advances the existing scene clock with the shared bounded helper, verifies both shell owners and completed scene, verifies NBT reload, and checks that further scene ticks cannot repeat the transaction. The unused second live crab is replaced with an unoccupied compatible shell. No production behavior, timeout or ownership assertion is relaxed.

Validation: candidate awaiting the current build and focused GameTest. Migration remains incomplete.
