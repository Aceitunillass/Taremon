# Salient evidence checkpoint

Candidate implementation; validation pending. Extends the existing bounded contextual learner
with at most 12 copied physiological/outcome episodes. Positive and negative evidence consolidate
separately; repetition, intensity, surprise, duration and relevance are recorded. Confidence
uses the existing prediction, never a second reward update or a new perceived target.

A stable outcome evidence UUID prevents duplicate delivery within a persisted 64-observation
window, including extension delivery. Distinct physical observations retain distinct identities.
This is bounded learning deduplication, not a world-resource transaction guarantee.

The optional versioned NBT subtree accepts legacy saves without fabricating memories. Current
sensors are not restored from recorded stimuli. Profile memory representation is independent
of provisional C: aggregate, producer and porous-minimum profiles retain associative learning
without allocating contextual episodes. All consciousness presets and physiological rates are
unchanged. Diagnostics omit organism/anchor identities and spatial addresses.

Tests cover consolidation, opposite valence, bounds, scope isolation, deduplication/reload,
measured-vs-physiological learning, associative mode at C=0, malformed/legacy persistence and
inspector privacy. Full migration remains open until alternate controllers, execution authority,
performance and the integration failure queue have been validated.
